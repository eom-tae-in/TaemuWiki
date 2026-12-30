#!/usr/bin/env python3
"""PART 27에서 함께 쓰는 작은 AWS.

진짜 `aws` 명령을 받는 흉내 서버(moto)를 켜고, 명령으로 무엇이 바뀔 때마다
그 내용대로 컨테이너 안에 네트워크를 만들어요. 진짜 AWS에는 아무것도 보내지 않아요.

  VPC, 인터넷 게이트웨이, NAT 게이트웨이, ENI를 하나씩 "네트워크 공간"으로 만들고
  라우팅 테이블은 ip rule과 ip route로, 보안 그룹과 네트워크 ACL은 nftables로 옮겨요.

이름(Name 태그)이 있는 ENI와 인스턴스가 컴퓨터 한 대가 돼요. Serve 태그는 그 컴퓨터가 여는 포트예요.
"""
import base64, glob, ipaddress, itertools, json, os, subprocess, sys, threading, time
from urllib.parse import parse_qs

os.environ.setdefault("MOTO_EC2_LOAD_DEFAULT_AMIS", "true")
import boto3
from botocore.config import Config
import logging
import moto.ec2.models.elastic_ip_addresses as eip_mod
from moto.server import DomainDispatcherApplication, create_backend_app
from werkzeug.serving import make_server

HERE = os.path.dirname(os.path.abspath(__file__))
net = ipaddress.ip_network

# 새로 받는 공인 주소는 문서용 대역에서 차례로 줘요
pool = (f"198.51.100.{n}" for n in itertools.count(100))
eip_mod.random_ip = lambda: next(pool)

def match_aws():
    """흉내 서버가 넘어가는 규칙 몇 가지를 진짜 AWS의 문서에 맞춰요: 서브넷의 크기, 비어 있는 주소만 나눠 주기"""
    from moto.ec2.exceptions import EC2ClientError
    from moto.ec2.models import EC2Backend
    make_subnet, make_eni = EC2Backend.create_subnet, EC2Backend.create_network_interface

    def create_subnet(self, vpc_id, cidr_block, *a, **k):
        if cidr_block and not 16 <= net(cidr_block, strict=False).prefixlen <= 28: raise EC2ClientError("InvalidSubnet.Range", f"The CIDR '{cidr_block}' is invalid.")
        return make_subnet(self, vpc_id, cidr_block, *a, **k)

    def create_network_interface(self, subnet, private_ip_address=None, *a, **k):
        s = self.get_subnet(subnet) if isinstance(subnet, str) else subnet
        want = private_ip_address[0] if isinstance(private_ip_address, list) and private_ip_address else private_ip_address
        used = {e.private_ip_address for e in self.enis.values() if e.subnet.id == s.id}
        if not want or ipaddress.ip_address(want) not in net(s.cidr_block):            # 진짜는 빈 주소 가운데 아무거나 줘요. 여기서는 앞에서부터 줘요
            want = next((str(x) for x in list(net(s.cidr_block).hosts())[3:] if str(x) not in used), None)
            if not want: raise EC2ClientError("InsufficientFreeAddressesInSubnet", "The specified subnet does not have enough free addresses to satisfy the request.")
        elif want in used: raise EC2ClientError("InvalidIPAddress.InUse", f"Address {want} is in use.")
        return make_eni(self, s, want, *a, **k)

    from moto.ec2.models.route_tables import Route
    from moto.ec2.models.subnets import Subnet

    def gone(r):                                                                       # 가리키던 것이 사라진 길
        return (r.nat_gateway and r.nat_gateway.state == "deleted") or (r.instance and r.instance._state.name == "terminated")

    def free_ip(self, instance):
        used = {e.private_ip_address for e in self.ec2_backend.enis.values() if e.subnet.id == self.id}
        return next(str(x) for x in list(net(self.cidr_block).hosts())[3:] if str(x) not in used)

    import itertools
    import moto.ec2.models.elastic_network_interfaces as cards
    borrowed = itertools.count(150)                                                    # 인스턴스가 켜질 때 빌려 쓰는 공인 주소
    cards.random_public_ip = lambda: f"198.51.100.{next(borrowed)}"
    Route.state, Subnet.get_available_subnet_ip = property(lambda r: "blackhole" if gone(r) else "active"), free_ip
    make_peer = EC2Backend.create_vpc_peering_connection

    def create_vpc_peering_connection(self, vpc, peer_vpc, *a, **k):                   # 주소가 겹치는 VPC끼리는 못 이어요
        p = make_peer(self, vpc, peer_vpc, *a, **k)
        if net(vpc.cidr_block).overlaps(net(peer_vpc.cidr_block)): p._status.code, p._status.message = "failed", "Failed due to incorrect VPC-ID, Account ID, or overlapping CIDR range"
        return p

    make_attach, find_routes = EC2Backend.create_transit_gateway_vpc_attachment, EC2Backend.search_transit_gateway_routes

    def attach_vpc(self, *a, **k):                                                     # 붙이면 기본 테이블이 그 VPC의 대역을 저절로 배워요
        x = make_attach(self, *a, **k)
        if self.transit_gateways[x.transit_gateway_id].options["DefaultRouteTablePropagation"] == "enable": self.enable_transit_gateway_route_table_propagation(x.id, x.transit_gateway_route_table.id)
        return x

    def search_routes(self, transit_gateway_route_table_id, filters, max_results=None):
        found, table = find_routes(self, transit_gateway_route_table_id, filters, max_results), self.transit_gateways_route_tables[transit_gateway_route_table_id]
        for p in table.route_table_propagation:
            cidr = self.get_vpc(p.resourceId).cidr_block
            if cidr not in table.routes and "active" in filters.get("state", ["active"]) and "propagated" in filters.get("type", ["propagated"]):
                found.append({"destinationCidrBlock": cidr, "prefixListId": "", "state": "active", "type": "propagated",
                              "transitGatewayAttachments": {"resourceId": p.resourceId, "resourceType": "vpc", "transitGatewayAttachmentId": p.transitGatewayAttachmentId}})
        return found

    # 인터페이스 엔드포인트와 로드밸런서도 서브넷마다 카드(ENI)를 하나씩 만들어요
    import moto.elbv2.models as elb
    from moto.elbv2.models import ELBv2Backend
    make_end, make_lb, drop_lb = EC2Backend.create_vpc_endpoint, ELBv2Backend.create_load_balancer, ELBv2Backend.delete_load_balancer

    def card(ec2, subnet_id, name, groups, about, ip=None):
        s = ec2.get_subnet(subnet_id)
        return ec2.create_network_interface(s, ip, group_ids=groups, description=about, tags={"Name": f"{name}-{s.availability_zone[-1]}"} if name else {})

    def create_vpc_endpoint(self, vpc_id, service_name, endpoint_type, policy_document, route_table_ids, subnet_ids=None, security_group_ids=None, tags=None, **k):
        if (endpoint_type or "").lower() != "interface": return make_end(self, vpc_id, service_name, endpoint_type or "Gateway", policy_document, route_table_ids, subnet_ids, security_group_ids=security_group_ids, tags=tags, **k)
        security_group_ids = security_group_ids or [next(g.id for g in self.groups[vpc_id].values() if g.name == "default")]       # 안 적으면 VPC의 기본 보안 그룹
        e = make_end(self, vpc_id, service_name, endpoint_type, policy_document, route_table_ids, [], security_group_ids=security_group_ids, tags=tags, **k)
        e.subnet_ids = list(subnet_ids or [])
        e.network_interface_ids = [card(self, s, (tags or {}).get("Name"), security_group_ids, f"VPC Endpoint Interface {e.id}").id for s in e.subnet_ids]
        what = service_name.rsplit(".", 1)[1]                                          # com.amazonaws.<리전>.<이름>이거나 com.amazonaws.vpce.<리전>.<이름>
        e.dns_entries = [{"dns_name": f"{e.id}-{e.id[5:13]}.{what}.{self.region_name}.vpce.amazonaws.com", "hosted_zone_id": "Z27"}]
        if ".vpce." in service_name: e.private_dns_enabled = False
        return e

    def create_load_balancer(self, name, security_groups, subnet_ids, subnet_mappings=None, *a, **k):
        kind = "net" if (a[1] if len(a) > 1 else k.get("loadbalancer_type")) == "network" else "app"
        elb.make_arn_for_load_balancer = lambda account_id, name, region_name, lb_id: f"arn:aws:elasticloadbalancing:{region_name}:{account_id}:loadbalancer/{kind}/{name}/{lb_id}"
        lb = make_lb(self, name, security_groups, subnet_ids, subnet_mappings, *a, **k)
        lb.cards = [card(self.ec2_backend, m["SubnetId"], name, security_groups or [], f"ELB {kind}/{name}/{lb.arn.rsplit('/', 1)[1]}", m.get("PrivateIPv4Address")).id
                    for m in (subnet_mappings or [{"SubnetId": x} for x in subnet_ids])]
        return lb

    def delete_load_balancer(self, arn):
        for x in getattr(self.load_balancers.get(arn), "cards", []): self.ec2_backend.enis.pop(x, None)
        return drop_lb(self, arn)

    # 대상의 상태: 로드밸런서의 카드(lb.py)가 확인해서 적어 둔 것을 보여 줘요. 빼낸 대상은 deregistration delay 동안 draining이에요
    pull = elb.FakeTargetGroup.deregister

    def deregister(self, targets):
        gone = {t["Id"]: dict(self.targets[t["Id"]], until=time.time() + int(self.attributes["deregistration_delay.timeout_seconds"])) for t in targets if t["Id"] in self.targets}
        pull(self, targets); self.leaving = getattr(self, "leaving", {}) | (gone if self.load_balancer_arns else {})

    def target_health(self, target_group_arn, targets=None):
        g = self.target_groups.get(target_group_arn)
        if g is None: raise elb.TargetGroupNotFoundError()
        found, out = {}, []
        for f in glob.glob(f"/run/lb/health/{target_group_arn.rsplit('/', 1)[1]}.*"):
            if f.endswith(".new"): continue
            for k, v in json.load(open(f)).items():
                if k not in found or v["state"] == "healthy": found[k] = v
        used = any(target_group_arn in str([x.default_actions[0].data] + [a.data for r in x.rules.values() for a in r.actions]) for lb in self.load_balancers.values() for x in lb.listeners.values())
        for t in g.targets.values():
            v = found.get(f"{t['Id']}:{t['Port']}", {"state": "initial", "reason": "Elb.RegistrationInProgress", "text": "Target registration is in progress"}) if used else {"state": "unused", "reason": "Target.NotInUse", "text": "Target group is not configured to receive traffic from the load balancer"}
            out.append(elb.FakeHealthStatus(t["Id"], t["Port"], g.health_check_port, v["state"], v.get("reason"), v.get("text")))
        for i, t in list(getattr(g, "leaving", {}).items()):
            if t["until"] > time.time() and i not in g.targets: out.append(elb.FakeHealthStatus(i, t["Port"], g.health_check_port, "draining", "Target.DeregistrationInProgress", "Target deregistration is in progress"))
        ask = {t["Id"] for t in targets or []}
        return [x for x in out if not ask or x.instance_id in ask]

    elb.FakeTargetGroup.deregister, ELBv2Backend.describe_target_health = deregister, target_health

    # 회사 망과의 VPN: 흉내 서버에 없는 명령(길 배우기, 고정 길)을 더해요
    from moto.core.responses import ActionResult
    from moto.ec2.models.vpn_connections import VPNConnection
    from moto.ec2.responses import EC2Response

    def learn(self):                                                                   # 회사 쪽 대역을 "배우기"를 켠 테이블에 적거나 지워요
        for t in self.route_tables.values():
            for g in getattr(t, "learns", ()):
                ways = set(DX["ways"] if DX["up"] else ()) | {w for x in self.vpn_connections.values() if x.state != "deleted" and x.vpn_gateway_id == g for w in getattr(x, "ways", ())}
                have = {r.destination_cidr_block for r in t.routes if getattr(r, "learned", False)}
                for w in ways - have:
                    if w not in {r.destination_cidr_block for r in t.routes}: self.create_route(t.id, w, gateway_id=g).learned = True
                for w in have - ways: self.delete_route(t.id, w)

    def answer(do):
        def act(self):
            do(self, self.ec2_backend); learn(self.ec2_backend); return ActionResult({"Return": True})
        return act

    EC2Backend.learn = learn
    wrote = Route.origin.fget
    Route.origin = property(lambda r: "EnableVgwRoutePropagation" if getattr(r, "learned", False) else wrote(r))
    EC2Response.enable_vgw_route_propagation = answer(lambda q, b: setattr(b.route_tables[q._get_param("RouteTableId")], "learns", getattr(b.route_tables[q._get_param("RouteTableId")], "learns", set()) | {q._get_param("GatewayId")}))
    EC2Response.create_vpn_connection_route = answer(lambda q, b: setattr(b.vpn_connections[q._get_param("VpnConnectionId")], "ways", getattr(b.vpn_connections[q._get_param("VpnConnectionId")], "ways", set()) | {q._get_param("DestinationCidrBlock")}))
    EC2Response.delete_vpn_connection_route = answer(lambda q, b: b.vpn_connections[q._get_param("VpnConnectionId")].ways.discard(q._get_param("DestinationCidrBlock")))
    VPNConnection.vgw_telemetry = property(lambda x: [{"OutsideIpAddress": a, "Status": state_of(i + 1)} for i, a in enumerate(OUTSIDE)])

    EC2Backend.create_vpc_endpoint, ELBv2Backend.create_load_balancer, ELBv2Backend.delete_load_balancer = create_vpc_endpoint, create_load_balancer, delete_load_balancer
    EC2Backend.create_transit_gateway_vpc_attachment, EC2Backend.search_transit_gateway_routes = attach_vpc, search_routes
    EC2Backend.create_subnet, EC2Backend.create_network_interface = create_subnet, create_network_interface
    EC2Backend.create_vpc_peering_connection = create_vpc_peering_connection


GUESTS = {"guest": "203.0.113.10", "office": "203.0.113.200", "pay": "192.0.2.80", "s3": "192.0.2.200", "secrets": "192.0.2.90"}   # 인터넷의 컴퓨터들
S3_RANGE = "192.0.2.192/26"
OUTSIDE = ("198.51.100.240", "198.51.100.241")                                         # VPN 연결 하나에 있는 터널 두 개의 AWS 쪽 공인 주소
LB_PUB = {}                                                                             # 인터넷용 로드밸런서의 카드가 받은 공인 주소(50부터)
DX = {"up": False, "ways": ["172.16.0.0/16"]}                                          # 전용선이 꽂혀 있는지, 그 선으로 알려 온 회사의 대역
AWS_NAMES = {"s3": "s3", "secretsmanager": "secrets"}                                  # AWS 서비스의 이름과 그 일을 하는 컴퓨터
LOCK = threading.RLock()
hosts, down_az, last = {}, set(), {}
no_dns, shifted = set(), {}                                                              # 로드밸런서의 이름에서 뺀 AZ, 손으로 트래픽을 옮긴 AZ(존 이동)


def sh(*cmd, stdin=None, ok=False):
    r = subprocess.run(cmd, input=stdin, text=True, capture_output=True)
    if r.returncode and not ok:
        print("실패:", " ".join(cmd), r.stderr[:600], file=sys.stderr, flush=True)
    return r.stdout


def ip(ns, *lines, ok=False):
    if lines: sh("ip", "-n", ns, "-force", "-batch", "-", stdin="\n".join(lines) + "\n", ok=ok)


def space(ns, forward=False):
    """네트워크 공간 하나. 이미 있으면 거짓"""
    if os.path.exists(f"/run/netns/{ns}"): return False
    sh("ip", "netns", "add", ns); ip(ns, "link set lo up")
    sh("ip", "netns", "exec", ns, "sysctl", "-qw", f"net.ipv4.ip_forward={int(forward)}", "net.ipv4.conf.all.rp_filter=0", "net.ipv4.conf.default.rp_filter=0")
    return True


def wire(a, dev_a, b, dev_b):
    sh("ip", "link", "add", dev_a, "netns", a, "type", "veth", "peer", "name", dev_b, "netns", b)
    ip(a, f"link set {dev_a} up"); ip(b, f"link set {dev_b} up")
    for ns, dev in ((a, dev_a), (b, dev_b)):
        sh("ip", "netns", "exec", ns, "ethtool", "-K", dev, "tx", "off", "gso", "off", "tso", "off", ok=True)
        sh("ip", "netns", "exec", ns, "sysctl", "-qw", f"net.ipv4.neigh.{dev}.proxy_delay=0", ok=True)       # 대신 하는 ARP 답을 바로 해요


def address(h):
    c = net(h["subnet"]["CidrBlock"]); ip(h["name"], f"addr add {h['ip']}/{c.prefixlen} dev eth0", f"route add default via {c[1]}")


def name_of(x, default=""):
    return next((t["Value"] for t in x.get("Tags", x.get("TagSet", [])) if t["Key"] == "Name"), default)


def tag(x, key):
    return next((t["Value"] for t in x.get("Tags", x.get("TagSet", [])) if t["Key"] == key), "")


def read():
    """흉내 서버에 적힌 것을 모두 읽어요"""
    c = boto3.client("ec2", endpoint_url="http://127.0.0.1:5000", config=Config(retries={"max_attempts": 1}))
    m = dict(vpcs=c.describe_vpcs()["Vpcs"], subnets=c.describe_subnets()["Subnets"], tables=c.describe_route_tables()["RouteTables"],
             groups=c.describe_security_groups()["SecurityGroups"], acls=c.describe_network_acls()["NetworkAcls"],
             enis=c.describe_network_interfaces()["NetworkInterfaces"], igws=c.describe_internet_gateways()["InternetGateways"],
             nats=[n for n in c.describe_nat_gateways()["NatGateways"] if n["State"] == "available"],
             peers=[p for p in c.describe_vpc_peering_connections()["VpcPeeringConnections"] if p["Status"]["Code"] == "active"],
             tgw=c.describe_transit_gateway_vpc_attachments()["TransitGatewayVpcAttachments"],
             tgw_tables=c.describe_transit_gateway_route_tables()["TransitGatewayRouteTables"],
             ends=[e for e in c.describe_vpc_endpoints()["VpcEndpoints"] if e["State"] != "deleted"],
             vgws=[g for g in c.describe_vpn_gateways()["VpnGateways"] if g.get("VpcAttachments")], vpns=[x for x in c.describe_vpn_connections()["VpnConnections"] if x["State"] != "deleted"],
             svcs=c.describe_vpc_endpoint_service_configurations()["ServiceConfigurations"],
             eips=c.describe_addresses()["Addresses"])
    b = boto3.client("elbv2", endpoint_url="http://127.0.0.1:5000", config=Config(retries={"max_attempts": 1}))
    pairs = lambda r: {x["Key"]: x["Value"] for x in r["Attributes"]}
    m["groups_of_targets"] = {g["TargetGroupArn"]: g for g in b.describe_target_groups()["TargetGroups"]}
    first = {x["InstanceId"]: x["PrivateIpAddress"] for r in c.describe_instances()["Reservations"] for x in r["Instances"] if x.get("PrivateIpAddress")} if m["groups_of_targets"] else {}
    for a, g in m["groups_of_targets"].items():
        g["Attributes"] = pairs(b.describe_target_group_attributes(TargetGroupArn=a))
        g["Targets"] = [(x["Target"]["Id"], first.get(x["Target"]["Id"], x["Target"]["Id"]), int(x["Target"].get("Port", g.get("Port")))) for x in b.describe_target_health(TargetGroupArn=a)["TargetHealthDescriptions"] if x["TargetHealth"]["State"] != "draining"]
    m["lbs"] = b.describe_load_balancers()["LoadBalancers"]
    w = boto3.client("wafv2", endpoint_url="http://127.0.0.1:5000", config=Config(retries={"max_attempts": 1})); acls = m["lbs"] and w.list_web_acls(Scope="REGIONAL")["WebACLs"]
    m["ipsets"] = {x["ARN"]: w.get_ip_set(Name=x["Name"], Scope="REGIONAL", Id=x["Id"])["IPSet"]["Addresses"] for x in w.list_ip_sets(Scope="REGIONAL")["IPSets"]} if acls else {}
    for l in m["lbs"]:
        l.setdefault("Scheme", "internet-facing")
        l["Attributes"] = pairs(b.describe_load_balancer_attributes(LoadBalancerArn=l["LoadBalancerArn"]))
        l["Listeners"] = b.describe_listeners(LoadBalancerArn=l["LoadBalancerArn"])["Listeners"]
        l["acl"] = w.get_web_acl_for_resource(ResourceArn=l["LoadBalancerArn"]).get("WebACL") if acls else None
        for x in l["Listeners"]: x["Rules"] = b.describe_rules(ListenerArn=x["ListenerArn"])["Rules"]
    for t in m["tgw_tables"]:
        k = dict(TransitGatewayRouteTableId=t["TransitGatewayRouteTableId"])
        t["learn"] = [x["TransitGatewayAttachmentId"] for x in c.get_transit_gateway_route_table_propagations(**k)["TransitGatewayRouteTablePropagations"]]
        t["see"] = [x["TransitGatewayAttachmentId"] for x in c.get_transit_gateway_route_table_associations(**k)["Associations"]]
        t["routes"] = c.search_transit_gateway_routes(**k, Filters=[{"Name": "state", "Values": ["active", "blackhole"]}])["Routes"]
    names = {}
    for r in c.describe_instances()["Reservations"]:
        for i in r["Instances"]:
            for n in i.get("NetworkInterfaces", []): names[n["NetworkInterfaceId"]] = (name_of(i), tag(i, "Serve"), i["State"]["Name"], i.get("SecurityGroups", []), i["InstanceId"], i.get("SourceDestCheck", True))
    m["instances"] = names
    return m


# ---------------------------------------------------------------- 만들기

def ports(rule):
    lo, hi = rule.get("FromPort", -1), rule.get("ToPort", -1)
    p = {"6": "tcp", "17": "udp", "1": "icmp"}.get(rule["IpProtocol"] if "IpProtocol" in rule else rule["Protocol"], rule.get("IpProtocol", rule.get("Protocol")))
    if "PortRange" in rule: lo, hi = rule["PortRange"]["From"], rule["PortRange"]["To"]
    if p in ("tcp", "udp"): return f"{p} dport {lo}-{hi}" if lo not in (-1, None) else f"meta l4proto {p}"
    return "meta l4proto icmp" if p == "icmp" else ""


KEY = "meta l4proto . ip saddr . ip daddr"      # 이 짝마다 패킷과 바이트를 세요
SETS = ("acc", "sg_in", "sg_out", "acl_in", "acl_out", "no_route", "not_mine")


def note(kind, h):
    """그 카드 앞을 지난(또는 막힌) 패킷을 주소와 포트별로 세요"""
    n = h["dev"].replace("-", "_")
    return [f"meta l4proto {{ tcp, udp }} update @{kind}__{n} {{ {KEY} . th sport . th dport counter }}", f"meta l4proto icmp update @{kind}__{n}__i {{ {KEY} counter }}"]


def all_of(h): return [h["ip"], *h.get("more", [])]                                     # 카드의 첫 주소와, 더 붙인 보조 주소들


def rules_of_vpc(vpc, m, mine, tables):
    group = {g["GroupId"]: g for g in m["groups"]}
    members = {}
    for h in hosts.values():
        for g in h["groups"]: members.setdefault(g, []).append(h)
    out = ["table ip vpc {"]
    for s in SETS:
        for n in (h["dev"].replace("-", "_") for h in mine):
            out += [f"set {s}__{n} {{ type inet_proto . ipv4_addr . ipv4_addr . inet_service . inet_service; flags dynamic; counter; size 65535; }}",
                    f"set {s}__{n}__i {{ type inet_proto . ipv4_addr . ipv4_addr; flags dynamic; counter; size 65535; }}"]
    chains, jump_out, jump_in, dead = [], [], [], []

    def sg(h, way):
        lines = ["ct state established,related return"]
        for gid in h["groups"]:
            for r in group.get(gid, {}).get("IpPermissions" if way == "in" else "IpPermissionsEgress", []):
                field, card = ("saddr", "iifname") if way == "in" else ("daddr", "oifname")
                who = [f"ip {field} {x['CidrIp']}" for x in r.get("IpRanges", [])] + [f"ip {field} {S3_RANGE}" for _ in r.get("PrefixListIds", [])]
                for pair in r.get("UserIdGroupPairs", []):               # 그룹을 적은 규칙은 그 그룹의 카드에서 바로 온 것만 봐요
                    who += [f"{card} \"{o['dev']}\"" + ("" if o.get("lb") else f" ip {field} {{ {', '.join(all_of(o))} }}") for o in members.get(pair["GroupId"], [])]
                lines += [f"{w} {ports(r)} return" for w in who]
        return lines + note(f"sg_{way}", h) + ["drop"]

    def acl(h, way):
        lines, same = [], f"ip {'saddr' if way == 'in' else 'daddr'} {h['subnet']['CidrBlock']} return"
        a = next((a for a in m["acls"] if any(x["SubnetId"] == h["subnet"]["SubnetId"] for x in a["Associations"])), None)
        for e in sorted((e for e in (a["Entries"] if a else []) if e["Egress"] == (way == "out") and "CidrBlock" in e), key=lambda e: e["RuleNumber"]):
            hit = f"ip {'saddr' if way == 'in' else 'daddr'} {e['CidrBlock']} {ports(e)}"
            lines += [hit + " return"] if e["RuleAction"] == "allow" else [f"{hit} {n}" for n in note(f"acl_{way}", h)] + [hit + " drop"]
        if a: lines += [f"ip saddr 0.0.0.0/0 {n}" for n in note(f"acl_{way}", h)] + ["drop"]          # 맞는 규칙이 없으면 막아요(번호가 *인 마지막 규칙)
        return [same] + lines

    for h in mine:
        n = h["dev"].replace("-", "_"); guard = h["kind"] == "host" and not (h.get("lb") and not h["groups"])          # NAT 게이트웨이와, 보안 그룹 없이 만든 NLB는 검사하지 않아요
        lines = [f'oifname "void" {x}' for x in note("no_route", h)] + ['oifname "void" drop']
        if h["check"]: lines += [f"ip saddr != {{ {', '.join(all_of(h))} }} {x}" for x in note("not_mine", h) + ["drop"]]
        chains += [(f"acl_out_{n}", acl(h, "out")), (f"acl_in_{n}", acl(h, "in"))]
        if guard: chains += [(f"sg_out_{n}", sg(h, "out")), (f"sg_in_{n}", sg(h, "in"))]
        chains.append((f"out_{n}", lines + [f"jump sg_out_{n}"] * guard + [f"jump acl_out_{n}"] + note("acc", h)))
        lines = [f"jump acl_in_{n}"]
        if h["check"]: lines += [f"ip daddr != {{ {', '.join(all_of(h))} }} {x}" for x in note("not_mine", h) + ["drop"]]
        chains.append((f"in_{n}", lines + [f"jump sg_in_{n}"] * guard + note("acc", h)))
        jump_out.append(f'"{h["dev"]}" : jump out_{n}'); jump_in.append(f'"{h["dev"]}" : jump in_{n}')
        if h["subnet"]["AvailabilityZone"] in down_az: dead += [f'iifname "{h["dev"]}" drop', f'oifname "{h["dev"]}" drop']
    for n, lines in chains: out += [f"chain {n} {{"] + ["  " + x for x in lines] + ["}"]
    out += ["chain quiet { type filter hook output priority 0; icmp type destination-unreachable drop", "}", "chain through { type filter hook forward priority 0;"] + dead
    if jump_out: out += [f"iifname vmap {{ {', '.join(jump_out)} }}", 'oifname "void" drop', f"oifname vmap {{ {', '.join(jump_in)} }}"]
    out += ["}", "}"]
    old = sh("ip", "netns", "exec", vpc["ns"], "nft", "list", "table", "ip", "vpc", ok=True)
    gone = [w.split()[1] for w in old.splitlines() if w.strip().startswith("chain ")]
    head = ["add table ip vpc", "flush table ip vpc"] + [f"delete chain ip vpc {c}" for c in gone]      # 규칙만 갈아 끼워요. 이어진 연결의 기억은 남아요
    sh("ip", "netns", "exec", vpc["ns"], "nft", "-f", "-", stdin="\n".join(head + out) + "\n")


def build():
    with LOCK:
        m = read()
        subnet = {s["SubnetId"]: s for s in m["subnets"]}
        vpcs = {}
        for v in m["vpcs"]:
            if v.get("IsDefault"): continue
            v["ns"] = "vpc-" + (name_of(v) or v["VpcId"][4:9]); vpcs[v["VpcId"]] = v
            if space(v["ns"], forward=True):
                sh("ip", "netns", "exec", v["ns"], "sysctl", "-qw", "net.ipv4.conf.all.proxy_arp=1", "net.ipv4.conf.default.proxy_arp=1",
                   "net.netfilter.nf_conntrack_tcp_loose=0", ok=True)
                space("x-" + v["ns"]); wire(v["ns"], "void", "x-" + v["ns"], "void"); ip(v["ns"], "addr add 169.254.0.1/30 dev void", "neigh add 169.254.0.2 lladdr 02:00:00:00:00:01 dev void")
                base = str(net(v["CidrBlock"])[2])
                ip(v["ns"], f"addr add {base}/32 dev lo")
                open(f"/run/{v['ns']}.hosts", "w").close()
                sh("ip", "netns", "exec", v["ns"], "dnsmasq", "--no-resolv", "--no-hosts", f"--listen-address={base}", "--bind-interfaces", f"--addn-hosts=/run/{v['ns']}.hosts",
                   f"--pid-file=/run/{v['ns']}.dns", "--user=root", ok=True)
                sh("ip", "netns", "exec", v["ns"], "nft", "-f", "-", stdin="""table ip ena {
 set over { type ipv4_addr; flags dynamic; counter; size 1024; }
 chain dns { type filter hook input priority -10; udp dport 53 meter ask { ip saddr limit rate over 1024/second burst 64 packets } update @over { ip saddr counter } drop; }
}
""")

        # 이름이 있는 ENI마다 컴퓨터 한 대, NAT 게이트웨이마다 한 대
        want = {}
        end_of = {e: x for x in m["ends"] for e in x.get("NetworkInterfaceIds", [])}
        lb_of = {e["NetworkInterfaceId"]: l for e in m["enis"] for l in m["lbs"] if e.get("Description", "") == "ELB " + l["LoadBalancerArn"].split("loadbalancer/")[1]}
        nat_eni = {a["NetworkInterfaceId"] for n in m["nats"] for a in n["NatGatewayAddresses"]}
        for e in m["enis"]:
            if e["VpcId"] not in vpcs or e["NetworkInterfaceId"] in nat_eni: continue
            iname, serve, state, igroups, _, look = m["instances"].get(e["NetworkInterfaceId"], ("", "", "running", [], "", True))
            n = name_of(e) or iname
            if not n or state != "running": continue
            pub = next((x["PublicIp"] for x in m["eips"] if x.get("NetworkInterfaceId") == e["NetworkInterfaceId"]), None)
            lent = e.get("Association", {}).get("PublicIp")
            if not pub and lent not in {x["PublicIp"] for x in m["eips"]}: pub = lent          # Elastic IP가 아니라 켤 때 빌린 주소
            want[n] = dict(name=n, dev=n[:15], kind="host", ip=e["PrivateIpAddress"], pub=pub, vpc=e["VpcId"], subnet=subnet[e["SubnetId"]], eni=e["NetworkInterfaceId"],
                           groups=[g["GroupId"] for g in (e.get("Groups") or igroups)], check=look and e.get("SourceDestCheck", True), serve=tag(e, "Serve") or serve,
                           more=[x["PrivateIpAddress"] for x in e.get("PrivateIpAddresses", []) if not x.get("Primary") and x["PrivateIpAddress"] != e["PrivateIpAddress"]])
            if e["NetworkInterfaceId"] in end_of: want[n].update(groups=[g["GroupId"] for g in end_of[e["NetworkInterfaceId"]]["Groups"]], router=True, end=end_of[e["NetworkInterfaceId"]])
            if e["NetworkInterfaceId"] in lb_of: want[n].update(router=True, lb=lb_of[e["NetworkInterfaceId"]], check=False, groups=lb_of[e["NetworkInterfaceId"]].get("SecurityGroups", []))
            if e["NetworkInterfaceId"] in lb_of and lb_of[e["NetworkInterfaceId"]]["Scheme"] != "internal": want[n]["pub"] = pub or LB_PUB.setdefault(e["NetworkInterfaceId"], f"198.51.100.{50 + len(LB_PUB)}")
        for n in m["nats"]:
            a, s = n["NatGatewayAddresses"][0], subnet[n["SubnetId"]]
            nm = name_of(n) or "nat-" + n["NatGatewayId"][4:8]
            want[nm] = dict(name=nm, dev=nm[:15], kind="nat", ip=a["PrivateIp"], pub=a.get("PublicIp"), vpc=s["VpcId"], subnet=s, eni=a["NetworkInterfaceId"], groups=[], check=False, serve="", id=n["NatGatewayId"])
        for n in [n for n in hosts if n not in want or any(hosts[n][k] != want[n][k] for k in ("ip", "vpc", "kind"))]:
            sh("ip", "netns", "pids", n) and sh("bash", "-c", f"ip netns pids {n} | xargs -r kill", ok=True)
            sh("ip", "-n", vpcs.get(hosts[n]["vpc"], {}).get("ns", "none"), "link", "del", hosts[n]["dev"], ok=True); sh("ip", "netns", "del", n, ok=True); del hosts[n]
        for n, h in want.items():
            ns = vpcs[h["vpc"]]["ns"]
            if n not in hosts:
                space(n, forward=(h["kind"] == "nat" or not h["check"] or h.get("router", False))); wire(ns, h["dev"], n, "eth0")
                address(h)
                os.makedirs(f"/etc/netns/{n}", exist_ok=True)
                open(f"/etc/netns/{n}/resolv.conf", "w").write(f"nameserver {net(vpcs[h['vpc']]['CidrBlock'])[2]}\noptions timeout:1 attempts:2\n")
                if h["kind"] == "nat":
                    sh("ip", "netns", "exec", n, "sysctl", "-qw", "net.netfilter.nf_conntrack_tcp_timeout_established=350", "net.netfilter.nf_conntrack_tcp_loose=0", ok=True)
                    sh("ip", "netns", "exec", n, "nft", "-f", "-", stdin='table ip nat {\n chain post { type nat hook postrouting priority 100; masquerade; }\n'
                       ' chain through { type filter hook forward priority 0; ct state invalid meta l4proto tcp reject with tcp reset; }\n'
                       ' set unasked { type ipv4_addr . ipv4_addr; flags dynamic; counter; size 65535; }\n'
                       ' chain in { type filter hook input priority 0; ct state new iifname "eth0" update @unasked { ip saddr . ip daddr counter } drop; }\n}\n')
            old = hosts.get(n, {})
            if h["serve"] and h["serve"] != old.get("serve"):
                sh("bash", "-c", f"pkill -f '^python3 {HERE}/serve.py {n} '", ok=True)
                subprocess.Popen(["ip", "netns", "exec", n, "python3", f"{HERE}/serve.py", n, *h["serve"].split()], stdout=subprocess.DEVNULL, stderr=open("/run/serve.log", "a"))
            if h["check"] != old.get("check", True) and not h["check"]: sh("ip", "netns", "exec", n, "sysctl", "-qw", "net.ipv4.ip_forward=1")
            hosts[n] = h
        for h in hosts.values():
            if h.get("lb"): balancer(h, m)
        for h in list(hosts.values()):
            if h.get("end"): private_link(h, m)
        # 인터넷 게이트웨이: 공인 주소와 사설 주소를 하나씩 짝지어 바꿔요
        igw_of = {}
        for g in m["igws"]:
            for a in g["Attachments"]:
                if a["VpcId"] in vpcs: igw_of[a["VpcId"]] = g["InternetGatewayId"]
        for i, (vid, v) in enumerate(vpcs.items()):
            gw, ns = "igw-" + v["ns"][4:], v["ns"]
            if vid in igw_of and space(gw, forward=True):
                wire(ns, "igw", gw, "vpc"); wire(gw, "world", "world", gw[:15])
                ip(gw, f"addr add 169.254.1.2/30 dev vpc", f"addr add 169.254.{2 + i}.2/30 dev world", f"route add default via 169.254.{2 + i}.1", f"route add {v['CidrBlock']} via 169.254.1.1")
                ip(ns, "addr add 169.254.1.1/30 dev igw"); ip("world", f"addr add 169.254.{2 + i}.1/30 dev {gw[:15]}")
            if vid not in igw_of and os.path.exists(f"/run/netns/{gw}"): sh("ip", "-n", ns, "link", "del", "igw", ok=True); sh("ip", "netns", "del", gw)
            if vid in igw_of:
                pairs = [(h["ip"], h["pub"]) for h in hosts.values() if h["vpc"] == vid and h["pub"]]
                nat = ["add table ip nat", "delete table ip nat", "table ip nat {", "set nopub { type ipv4_addr . ipv4_addr; flags dynamic; counter; size 65535; }", "chain pre { type nat hook prerouting priority -100;"]
                nat += [f'iifname "world" ip daddr {b} dnat to {a}' for a, b in pairs] + ["}", "chain post { type nat hook postrouting priority 100;"]
                nat += [f'oifname "world" ip saddr {a} snat to {b}' for a, b in pairs] + ["}", "chain through { type filter hook forward priority 0;"]
                have = ", ".join(a for a, _ in pairs)
                nat += [f'iifname "vpc" {"ip saddr != { " + have + " }" if have else ""} update @nopub {{ ip saddr . ip daddr counter }} drop'] + ["}", "}"]
                sh("ip", "netns", "exec", gw, "nft", "-f", "-", stdin="\n".join(nat) + "\n")
                ip("world", *[f"route replace {b}/32 via 169.254.{2 + i}.2" for _, b in pairs])

        for a in m["peers"]: peer(a, vpcs)
        if m["tgw"]: transit(m, vpcs)

        # S3로 가는 게이트웨이 엔드포인트
        for v in vpcs.values():
            if any(e["VpcId"] == v["VpcId"] and e.get("VpcEndpointType", "Gateway") == "Gateway" for e in m["ends"]) and "s3ep" not in sh("ip", "-n", v["ns"], "-br", "link"):
                k = list(vpcs).index(v["VpcId"])
                wire(v["ns"], "s3ep", "s3", f"ep{k}"); ip("s3", f"addr add 169.254.{40 + k}.2/30 dev ep{k}", f"route add {v['CidrBlock']} via 169.254.{40 + k}.1"); ip(v["ns"], f"addr add 169.254.{40 + k}.1/30 dev s3ep")

        company(m, vpcs)
        names = "".join(f"{h['pub']} {h['lb']['DNSName']}\n" for h in hosts.values() if h.get("lb") and h["pub"] and h["subnet"]["AvailabilityZone"] not in no_dns | set(shifted.values()))      # 인터넷의 손님도 로드밸런서의 이름을 알아요
        for g in GUESTS: os.makedirs(f"/etc/netns/{g}", exist_ok=True); open(f"/etc/netns/{g}/hosts", "w").write("127.0.0.1 localhost\n" + names)
        for v in vpcs.values(): routes(v, m)
        for v in vpcs.values():
            rules_of_vpc(v, m, [h for h in hosts.values() if h["vpc"] == v["VpcId"]], None)
            lines = [f"{h['ip']} {h['name']}" for h in hosts.values() if h["vpc"] == v["VpcId"]] + [f"{GUESTS['pay']} pay.example.net"]
            names = {f"{k}.ap-northeast-2.amazonaws.com": [GUESTS[w]] for k, w in AWS_NAMES.items()}
            for e in m["ends"]:                                                        # 엔드포인트의 이름, 그리고 "사설 DNS"를 켰으면 서비스의 원래 이름까지 카드의 주소로
                at = [h["ip"] for h in hosts.values() if h.get("end", {}).get("VpcEndpointId") == e["VpcEndpointId"]]
                if e["VpcId"] != v["VpcId"] or not at: continue
                names[e["DnsEntries"][0]["DnsName"]] = at
                if e.get("PrivateDnsEnabled"): names[e["ServiceName"].rsplit(".", 1)[1] + ".ap-northeast-2.amazonaws.com"] = at
            names |= {l["DNSName"]: [h["ip"] for h in hosts.values() if h.get("lb", {}).get("LoadBalancerArn") == l["LoadBalancerArn"]] for l in m["lbs"] if l["Scheme"] == "internal"}
            lines += [f"{a} {k}" for k, w in names.items() for a in w]
            extra = f"/run/{v['ns']}.extra"
            if os.path.exists(extra): lines += open(extra).read().split("\n")
            open(f"/run/{v['ns']}.hosts", "w").write("\n".join(lines) + "\n")
            sh("bash", "-c", f"kill -HUP $(cat /run/{v['ns']}.dns)", ok=True)
        last.update(m)


def routes(v, m):
    """라우팅 테이블 하나를 커널의 테이블 하나로. 어느 테이블을 볼지는 나온 카드(서브넷)로 골라요"""
    ns, mine = v["ns"], [h for h in hosts.values() if h["vpc"] == v["VpcId"]]
    nat = {h.get("id"): h for h in mine if h["kind"] == "nat"}; by_eni = {h["eni"]: h for h in mine}
    by_vm = {x[4]: by_eni[e] for e, x in m["instances"].items() if e in by_eni}
    tables = [t for t in m["tables"] if t["VpcId"] == v["VpcId"]]
    sh("ip", "-n", ns, "rule", "flush"); lines = ["rule add pref 32000 lookup main"]
    links = sh("ip", "-n", ns, "-br", "link")
    for i, t in enumerate(tables):
        no = 100 + i; sh("ip", "-n", ns, "route", "flush", "table", str(no), ok=True)
        special = [r for r in t["Routes"] if r.get("GatewayId") != "local" and "DestinationCidrBlock" in r and net(r["DestinationCidrBlock"]).subnet_of(net(v["CidrBlock"]))]
        inside = [h for h in mine if not any(ipaddress.ip_address(h["ip"]) in net(r["DestinationCidrBlock"]) for r in special)]
        lines += [f"route add {h['ip']}/32 dev {h['dev']} table {no}" for h in inside] + [f"route add {a}/32 via {h['ip']} dev {h['dev']} onlink table {no}" for h in inside for a in h.get("more", [])]
        lines += [f"route add {c['CidrBlock']} dev void via 169.254.0.2 table {no}" for c in v.get("CidrBlockAssociationSet", [{"CidrBlock": v["CidrBlock"]}])]
        lines.append(f"route add default via 169.254.0.2 dev void metric 9999 table {no}")
        for r in t["Routes"]:
            to = r.get("DestinationCidrBlock") or (S3_RANGE if "DestinationPrefixListId" in r else None)
            if not to or r.get("GatewayId") == "local": continue
            how = "dev void via 169.254.0.2" if r.get("State") == "blackhole" else None     # 끝이 사라진 길: 더 넓은 줄로 넘어가지 않고 버려요
            if how: pass
            elif r.get("GatewayId", "").startswith("igw-") and " igw@" in "\n " + links.replace("\n", "\n "): how = "via 169.254.1.2 dev igw"
            elif r.get("GatewayId", "").startswith("vgw-") and "vgw@" in links: how = "via 169.254.3.2 dev vgw"
            elif r.get("GatewayId", "").startswith("vpce-"): how = f"via 169.254.{40 + list(x['VpcId'] for x in m['vpcs'] if not x.get('IsDefault')).index(v['VpcId'])}.2 dev s3ep"
            elif r.get("NatGatewayId") in nat: how = f"via {nat[r['NatGatewayId']]['ip']} dev {nat[r['NatGatewayId']]['dev']} onlink"
            elif r.get("InstanceId") in by_vm: how = f"via {by_vm[r['InstanceId']]['ip']} dev {by_vm[r['InstanceId']]['dev']} onlink"
            elif r.get("NetworkInterfaceId") in by_eni: how = f"via {by_eni[r['NetworkInterfaceId']]['ip']} dev {by_eni[r['NetworkInterfaceId']]['dev']} onlink"
            elif r.get("VpcPeeringConnectionId"): how = "dev p" + r["VpcPeeringConnectionId"][4:12]
            elif r.get("TransitGatewayId"): how = "dev tgw"
            if how: lines.append(f"route add {to} {how} table {no}")
        for h in mine:
            sid = h["subnet"]["SubnetId"]
            own = any(a.get("SubnetId") == sid for a in t["Associations"]); main = any(a.get("Main") for a in t["Associations"])
            if own or (main and not any(a.get("SubnetId") == sid for x in tables for a in x["Associations"])): lines.append(f"rule add pref 100 iif {h['dev']} lookup {no}")
        for a in t["Associations"]:
            if a.get("GatewayId", "").startswith("igw-"): lines.append(f"rule add pref 90 iif igw lookup {no}")
    # 바깥(인터넷, 다른 VPC)에서 들어온 것은 VPC 안으로만 가요. 거쳐서 다른 곳으로는 못 가요
    sh("ip", "-n", ns, "route", "flush", "table", "50", ok=True)
    lines += [f"route add {h['ip']}/32 dev {h['dev']} table 50" for h in mine] + [f"route add {a}/32 via {h['ip']} dev {h['dev']} onlink table 50" for h in mine for a in h.get("more", [])] + ["route add blackhole default table 50", "rule add pref 200 lookup 50"]
    k = 0; marks = []                                                                  # NLB가 손님의 주소를 그대로 두고 넘긴 연결은, 답도 그 NLB를 거쳐 돌아가야 해요
    for h in (h for h in mine if h.get("lb", {}).get("Type") == "network"):
        k += 1; sh("ip", "-n", ns, "route", "flush", "table", str(60 + k), ok=True)
        lines += [f"route add default via {h['ip']} dev {h['dev']} onlink table {60 + k}", f"rule add pref 5 fwmark {k} lookup {60 + k}"]; marks += [f'iifname "{h["dev"]}" ct state new ct mark set {k}', f'iifname != "{h["dev"]}" ct mark {k} meta mark set {k}']
    sh("ip", "netns", "exec", ns, "nft", "-f", "-", stdin="\n".join(["add table ip back", "delete table ip back", "table ip back {", "chain in { type filter hook prerouting priority -140;", *marks, "}", "}"]) + "\n")
    lines += [f"rule add pref 10 from all to {net(v['CidrBlock'])[2]} lookup local"]
    lines += [f"route replace {h['ip']}/32 dev {h['dev']}" for h in mine]
    ip(ns, *lines)


def balancer(h, m):
    """로드밸런서의 카드 하나에 줄 설정을 적고, 처음이면 lb.py를 켜요"""
    l, groups, listeners = h["lb"], {}, []
    zone = {s["AvailabilityZone"]: s for s in m["subnets"]}; where = {x["ip"]: x["subnet"]["AvailabilityZone"] for x in hosts.values() if x["vpc"] == h["vpc"]}
    for x in l["Listeners"]:
        used = [a.get("TargetGroupArn") for r in x["Rules"] for a in r["Actions"]] + [g["TargetGroupArn"] for r in x["Rules"] for a in r["Actions"] for g in a.get("ForwardConfig", {}).get("TargetGroups", [])]
        for g in (m["groups_of_targets"].get(a) for a in used if a):
            if not g: continue
            a, tcp = g["Attributes"], g["HealthCheckProtocol"] == "TCP"; way = a.get("load_balancing.cross_zone.enabled", "use_load_balancer_configuration")
            keep = a.get("preserve_client_ip.enabled", "true" if g["TargetType"] == "instance" else "false") == "true"
            groups[g["TargetGroupArn"]] = dict(protocol=g["HealthCheckProtocol"], port=g["HealthCheckPort"], path=g.get("HealthCheckPath") or "/", codes=g.get("Matcher", {}).get("HttpCode", "200"), interval=g["HealthCheckIntervalSeconds"], timeout=g["HealthCheckTimeoutSeconds"],
                up=g["HealthyThresholdCount"], down=g["UnhealthyThresholdCount"], preserve=keep, cross=l["Type"] == "application" and way != "false" or way == "true" or (way.startswith("use") and l["Attributes"].get("load_balancing.cross_zone.enabled") == "true"),
                targets={f"{i}:{p}": (ip_, p, where.get(ip_, h["subnet"]["AvailabilityZone"])) for i, ip_, p in g["Targets"]})
        last_rule = next(r for r in x["Rules"] if r["Priority"] == "default")
        listeners.append(dict(port=x["Port"], group=last_rule["Actions"][-1].get("TargetGroupArn"), do=last_rule["Actions"][-1],
            rules=[{"if": [(c["Field"], c.get("Values") or c.get("PathPatternConfig", c.get("HostHeaderConfig", {})).get("Values", [])) for c in r["Conditions"]], "do": r["Actions"][-1]} for r in sorted((r for r in x["Rules"] if r["Priority"] != "default"), key=lambda r: int(r["Priority"]))]))
    os.makedirs("/run/lb", exist_ok=True); f = f"/run/lb/{h['name']}.json"; new = not os.path.exists(f)
    open(f + ".new", "w").write(json.dumps(dict(id=l["LoadBalancerArn"].split("loadbalancer/")[1], type=l["Type"], az=h["subnet"]["AvailabilityZone"], shifted=list(shifted.values()), idle=int(l["Attributes"].get("idle_timeout.timeout_seconds", 60)), connect=10, groups=groups, listeners=listeners, acl=l.get("acl"), ipsets=m["ipsets"]), default=lambda b: base64.b64encode(b).decode())); os.replace(f + ".new", f)
    if new: subprocess.Popen(["ip", "netns", "exec", h["name"], "python3", f"{HERE}/lb.py", h["name"]], stdout=subprocess.DEVNULL, stderr=open("/run/serve.log", "a"))


def private_link(h, m):
    """인터페이스 엔드포인트의 카드 하나: 받은 것을 서비스 쪽으로 넘기는 한 방향의 문. 두 VPC의 라우팅과는 상관이 없어요"""
    if "svc@" in sh("ip", "-n", h["name"], "-br", "link"): return
    name = h["end"]["ServiceName"]; svc = next((s for s in m["svcs"] if s["ServiceName"] == name), None)
    if svc:                                                                            # 우리가 만든 서비스: 같은 AZ의 NLB로 가요
        to = next((x["name"] for x in hosts.values() if x.get("lb", {}).get("LoadBalancerArn") in svc.get("NetworkLoadBalancerArns", []) and x["subnet"]["AvailabilityZone"] == h["subnet"]["AvailabilityZone"]), None)
    else: to = AWS_NAMES.get(name.rsplit(".", 1)[1])
    if not to: return print("실패: 엔드포인트가 갈 곳이 없어요", name, file=sys.stderr, flush=True)
    k = private_link.no = getattr(private_link, "no", 0) + 1; a, b = f"169.254.{60 + k}.1", f"169.254.{60 + k}.2"
    wire(h["name"], "svc", to, f"ep{k}"); ip(h["name"], f"addr add {a}/30 dev svc"); ip(to, f"addr add {b}/30 dev ep{k}", f"route add default via {a} dev ep{k} table {200 + k}", f"rule add pref 50 fwmark {k} lookup {200 + k}")
    hide = 'oifname "svc" masquerade;' if svc else ""                                  # AWS 서비스에는 부른 쪽의 사설 주소가 보이고, 우리가 만든 서비스에는 NLB의 주소가 보여요
    sh("ip", "netns", "exec", h["name"], "nft", "-f", "-", stdin=f'table ip ep {{\n chain pre {{ type nat hook prerouting priority -100; iifname "eth0" ip daddr {h["ip"]} dnat to {b}; }}\n chain post {{ type nat hook postrouting priority 100; {hide} }}\n}}\n')
    if not svc: sh("ip", "netns", "exec", to, "nft", "-f", "-", stdin=f'table ip back {{\n chain in {{ type filter hook prerouting priority -150; iifname "ep{k}" ct mark set {k}; }}\n chain out {{ type route hook output priority -150; ct mark != 0 meta mark set ct mark; }}\n}}\n')


def state_of(no):
    f = f"/run/vpn/aws{no}.state"; return open(f).read() if os.path.exists(f) else "DOWN"


def company(m, vpcs):
    """회사(office 203.0.113.200 뒤의 172.16.0.0/16)와 VPC를 VPN 터널 둘과 전용선으로 이어요"""
    g = next((g for g in m["vgws"] if g["VpcAttachments"][0]["VpcId"] in vpcs), None)
    if not g: return
    v = vpcs[g["VpcAttachments"][0]["VpcId"]]; os.makedirs("/run/vpn", exist_ok=True)
    if space("vgw", forward=True):
        wire(v["ns"], "vgw", "vgw", "vpc"); wire("vgw", "world", "world", "vgw"); ip(v["ns"], "addr add 169.254.3.1/30 dev vgw"); ip("world", "addr add 169.254.30.1/30 dev vgw", *[f"route add {a}/32 via 169.254.30.2" for a in OUTSIDE])
        ip("vgw", "addr add 169.254.3.2/30 dev vpc", "addr add 169.254.30.2/30 dev world", *[f"addr add {a}/32 dev lo" for a in OUTSIDE], f"route add {v['CidrBlock']} via 169.254.3.1", "route add default via 169.254.30.1")
        sh("ip", "netns", "exec", "vgw", "nft", "-f", "-", stdin="table ip quiet { chain out { type filter hook output priority 0; icmp type destination-unreachable drop; }\n}\n")     # 큰 패킷을 버리면서 알려 주지 않아요
        space("desk"); wire("office", "lan", "desk", "eth0"); ip("office", "addr add 172.16.1.1/24 dev lan"); ip("desk", "addr add 172.16.1.10/24 dev eth0", "route add default via 172.16.1.1")
        sh("ip", "netns", "exec", "office", "sysctl", "-qw", "net.ipv4.ip_forward=1")
    for x in m["vpns"][:1]:
        mine = vpn_ways(x["VpnConnectionId"])
        for i, a in enumerate(OUTSIDE):
            for side, inside, to in (("aws", f"169.254.{21 + i}.1/30", mine), ("office", f"169.254.{21 + i}.2/30", [v["CidrBlock"]])):
                f = f"/run/vpn/{side}{i + 1}"; new = not os.path.exists(f)
                open(f, "w").write("\n".join([inside] + [f"{w} metric {21 + i}" for w in to]))
                if new:
                    key = company.key = getattr(company, "key", os.urandom(20).hex()); ends = (a, GUESTS["office"]); ends = ends if side == "aws" else ends[::-1]
                    subprocess.Popen(["ip", "netns", "exec", {"aws": "vgw"}.get(side, side), "/opt/aws/bin/python", f"{HERE}/tunnel.py", f"tun{i + 1}", *ends, str(0x27090001 + i), key, f], stdout=subprocess.DEVNULL, stderr=open("/run/serve.log", "a"))
    have = "dx0@" in sh("ip", "-n", "vgw", "-br", "link")
    if DX["up"] and not have:
        wire("vgw", "dx0", "office", "dx0"); ip("vgw", "addr add 169.254.41.1/30 dev dx0", *[f"route add {w} via 169.254.41.2 metric 10" for w in DX["ways"]]); ip("office", "addr add 169.254.41.2/30 dev dx0", f"route add {v['CidrBlock']} via 169.254.41.1 metric 10")
    if have and not DX["up"]: sh("ip", "-n", "vgw", "link", "del", "dx0")


def vpn_ways(vpn):
    from moto.ec2.models import ec2_backends
    return sorted(getattr(ec2_backends["123456789012"]["ap-northeast-2"].vpn_connections[vpn], "ways", ()))


def peer(p, vpcs):
    a, b = p["RequesterVpcInfo"]["VpcId"], p["AccepterVpcInfo"]["VpcId"]
    dev = "p" + p["VpcPeeringConnectionId"][4:12]
    if a in vpcs and b in vpcs and dev not in sh("ip", "-n", vpcs[a]["ns"], "-br", "link"): wire(vpcs[a]["ns"], dev, vpcs[b]["ns"], dev)


def transit(m, vpcs):
    """Transit Gateway: VPC마다 선 하나로 이어진 라우터. 붙은 VPC가 어느 테이블을 볼지(association)는 들어온 선으로 고르고, 테이블은 전파(propagation)와 손으로 적은 길로 채워요"""
    if space("tgw", forward=True): ip("tgw", "addr add 169.254.255.1/32 dev lo")          # 주소가 하나도 없으면 옆에서 ARP에 답하지 않아요
    dev = {}
    for a in m["tgw"]:
        if a["VpcId"] not in vpcs or a["State"] not in ("available", "pending"): continue
        v = vpcs[a["VpcId"]]; dev[a["TransitGatewayAttachmentId"]] = ("to-" + v["ns"][4:][:11], v)
        if "tgw@" not in sh("ip", "-n", v["ns"], "-br", "link"): wire("tgw", dev[a["TransitGatewayAttachmentId"]][0], v["ns"], "tgw")
    sh("ip", "netns", "exec", "tgw", "sysctl", "-qw", "net.ipv4.conf.all.proxy_arp=1", "net.ipv4.conf.default.proxy_arp=1", ok=True)
    sh("ip", "-n", "tgw", "rule", "flush"); lines = ["rule add pref 32000 lookup main"]
    for i, t in enumerate(m["tgw_tables"]):
        no = 100 + i; sh("ip", "-n", "tgw", "route", "flush", "table", str(no), ok=True); lines.append(f"route add blackhole default metric 9999 table {no}")
        for x in t["learn"]:
            if x in dev: lines.append(f"route replace {dev[x][1]['CidrBlock']} dev {dev[x][0]} table {no}")
        for r in t["routes"]:
            to = next((x["TransitGatewayAttachmentId"] for x in r.get("TransitGatewayAttachments", [])), None)
            if r.get("Type") == "static" and (r["State"] == "blackhole" or to in dev):
                lines.append(f"route replace {'blackhole ' if r['State'] == 'blackhole' else ''}{r['DestinationCidrBlock']}{'' if r['State'] == 'blackhole' else ' dev ' + dev[to][0]} table {no}")
        lines += [f"rule add pref 100 iif {dev[x][0]} lookup {no}" for x in t["see"] if x in dev]
    ip("tgw", *lines)


# ---------------------------------------------------------------- 보기

def elements(ns, table):
    """그 공간의 표에 쌓인 것: (모은 곳의 이름, 주소와 포트, 세어 둔 수)"""
    r = sh("ip", "netns", "exec", ns, "nft", "-j", "list", "table", "ip", table, ok=True)
    for x in json.loads(r)["nftables"] if r else []:
        for e in x.get("set", {}).get("elem", []):
            yield x["set"]["name"].split("__"), e["elem"]["val"]["concat"], e["elem"]["counter"]


def shops(): return [x for x in last.get("vpcs", []) if not x.get("IsDefault")]


def flows(who=""):
    """VPC Flow Logs의 기본 모양(버전 2)으로 적어요"""
    now, rows, proto = int(time.time()), [], {"tcp": 6, "udp": 17, "icmp": 1}
    for v in shops():
        for name, key, c in elements(v["ns"], "vpc"):
            h = next((h for h in hosts.values() if h["dev"].replace("-", "_") == name[1] and h["vpc"] == v["VpcId"]), None)
            if not h or name[0] in ("no_route", "not_mine") or (who and h["name"] not in who.split(",")): continue
            p = key[3:] or [0, 0]
            rows.append((h["name"], f"2 123456789012 {h['eni'][:12]} {key[1]} {key[2]} {p[0]} {p[1]} {proto.get(key[0], key[0])} {c['packets']} {c['bytes']} {now - 60} {now} {'ACCEPT' if name[0] == 'acc' else 'REJECT'} OK"))
    return "".join(r + "\n" for _, r in sorted(rows))


WHY = {"sg_in": "{} 앞의 보안 그룹(들어오기)", "sg_out": "{} 앞의 보안 그룹(나가기)", "acl_in": "{} 서브넷의 ACL(들어오기)", "acl_out": "{} 서브넷의 ACL(나가기)",
       "no_route": "{} 서브넷의 라우팅 테이블에 갈 길이 없음", "not_mine": "{}의 출발지·목적지 검사"}


def why():
    """막힌 패킷과 막은 자리. 진짜 AWS에는 이런 명령이 없고, 흐름 로그와 Reachability Analyzer로 짐작해요"""
    rows = []
    for x in shops():
        for name, key, c in elements(x["ns"], "vpc"):
            if name[0] not in WHY: continue
            p = key[3:]                                              # 임시 포트(32768부터)는 볼 필요가 없어서 빼요
            src, dst = (a + (f":{q}" if q and q < 32768 else "") for a, q in zip(key[1:3], p or (0, 0)))
            rows.append(f"{src} > {dst}   {WHY[name[0]].format(name[1].replace('_', '-'))}")
        for h in hosts.values():
            if h["kind"] == "nat" and h["vpc"] == x["VpcId"]: rows += [f"{key[0]} > {key[1]}   {h['name']}: 안에서 먼저 연 연결이 아님" for _, key, c in elements(h["name"], "nat")]
        for _, key, c in elements("igw-" + x["ns"][4:], "nat"): rows.append(f"{key[0]} > {key[1]}   인터넷 게이트웨이: 공인 주소가 없음")
    return "".join(r + "\n" for r in sorted(set(rows))) or "막힌 것이 없어요\n"


def clear():
    for x in shops():
        for ns, table in ((x["ns"], "vpc"), ("igw-" + x["ns"][4:], "nat"), *((h["name"], "nat") for h in hosts.values() if h["kind"] == "nat" and h["vpc"] == x["VpcId"])): sh("ip", "netns", "exec", ns, "nft", "-f", "-", stdin="".join(f"flush set ip {table} {n}\n" for n in {"__".join(k) for k, _, _ in elements(ns, table)}), ok=True)
    return ""


def ids(name):
    """이름으로 아이디를 찾아요"""
    for kind, key in (("vpcs", "VpcId"), ("subnets", "SubnetId"), ("tables", "RouteTableId"), ("acls", "NetworkAclId"), ("igws", "InternetGatewayId"), ("nats", "NatGatewayId"), ("enis", "NetworkInterfaceId"), ("ends", "VpcEndpointId"), ("vgws", "VpnGatewayId"), ("vpns", "VpnConnectionId")):
        for x in last.get(kind, []):
            if name_of(x) == name: return x[key]
    for g in last.get("groups", []):
        if g["GroupName"] == name: return g["GroupId"]
    return hosts[name]["eni"] if name in hosts else ""


def far(name, ms):
    """그 컴퓨터를 멀리 옮긴 것처럼, 오가는 패킷을 붙잡았다가 늦게 건네요. ms는 왕복이에요"""
    with LOCK:
        h, mid = hosts[name], "far-" + name
        ns = next(x["ns"] for x in shops() if x["VpcId"] == h["vpc"])
        if space(mid):
            sh("ip", "-n", ns, "link", "del", h["dev"]); wire(ns, h["dev"], mid, "west"); wire(mid, "east", name, "eth0"); address(h)
            subprocess.Popen(["ip", "netns", "exec", mid, "python3", f"{HERE}/late.py", f"/run/{mid}"], stderr=open("/run/serve.log", "a"))
        open(f"/run/{mid}", "w").write(ms)
        build()
    time.sleep(0.3)
    return ""


def ena(who):
    """그 카드에서 DNS로 너무 자주 물어서 버려진 수(진짜는 ethtool -S eth0에서 봐요)"""
    h = hosts[who]; ns = next(x["ns"] for x in shops() if x["VpcId"] == h["vpc"])
    r = json.loads(sh("ip", "netns", "exec", ns, "nft", "-j", "list", "set", "ip", "ena", "over"))["nftables"]
    n = next((e["elem"]["counter"]["packets"] for x in r for e in x.get("set", {}).get("elem", []) if e["elem"]["val"] == h["ip"]), 0)
    return f"linklocal_allowance_exceeded: {n}\n"


def speed(name, flow, total):
    """그 컴퓨터가 보내는 속도의 한도(1초에 MB). flow는 연결 하나(serve.py가 지켜요), total은 모두 더한 것"""
    open(f"/run/{name}.flow", "w").write(flow)
    sh("ip", "netns", "exec", name, "tc", "qdisc", "replace", "dev", "eth0", "root", "tbf", "rate", f"{int(total) * 8}mbit", "burst", "64k", "latency", "50ms")
    return ""


def serving(name, state):
    """그 컴퓨터의 앱(serve.py)을 끄거나 켜요. 컴퓨터는 켜져 있어요"""
    h = hosts[name]; sh("bash", "-c", f"pkill -f '^python3 {HERE}/serve.py {name} '", ok=True)
    if state == "up": subprocess.Popen(["ip", "netns", "exec", name, "python3", f"{HERE}/serve.py", name, *h["serve"].split()], stdout=subprocess.DEVNULL, stderr=open("/run/serve.log", "a"))
    return ""


def sick(name, code):
    """그 앱의 /health가 이 번호로 답하게 해요. 200이면 다시 건강해요"""
    open(f"/run/{name}.sick", "w").write(code); return ""


def waf_log(name): return "".join(open(f).read() for f in sorted(glob.glob(f"/run/lb/{name}-?.waf")))


def alb_log(name): return "".join(open(f).read() for f in sorted(glob.glob(f"/run/lb/{name}-?.log")))


def dx(state):
    """전용선을 꽂거나 뽑아요. 진짜는 통신 사업자와 계약하고 케이블을 연결하는 일이라 명령 하나로 되지 않아요"""
    from moto.ec2.models import ec2_backends
    DX["up"] = state == "up"; ec2_backends["123456789012"]["ap-northeast-2"].learn(); build(); return ""


def tunnel(no, state):
    """인터넷에서 그 터널의 패킷을 버리거나(down) 다시 지나가게(up) 해요"""
    a = OUTSIDE[int(no) - 1]
    sh("ip", "netns", "exec", "world", "nft", "-f", "-", stdin=f"add table ip cut{no}\ndelete table ip cut{no}\n" + (f"table ip cut{no} {{ chain c {{ type filter hook forward priority 0; ip daddr {a} drop; ip saddr {a} drop; }}\n}}\n" if state == "down" else "")); return ""


def az(letter, state):
    """AZ 하나를 통째로 멈춰요. 로드밸런서의 이름에서 그 AZ의 주소가 빠지는 데는 10초(이 실습에서 정한 시간)가 걸려요"""
    z = f"ap-northeast-2{letter}"; (down_az.add if state == "down" else down_az.discard)(z); build()
    def later():
        (no_dns.add if z in down_az else no_dns.discard)(z); build()
    threading.Timer(10, later).start(); return ""


def zonal_shift(method, path, body):
    """존 이동(aws arc-zonal-shift). 로드밸런서의 이름에서 그 AZ를 빼고, 다른 AZ의 카드도 그 AZ의 대상에게 안 보내게 해요"""
    zone = {s["AvailabilityZoneId"]: s["AvailabilityZone"] for s in last.get("subnets", [])}; now = time.time()
    if method == "POST" and next(l for l in last["lbs"] if l["LoadBalancerArn"] == body["resourceIdentifier"])["Attributes"].get("zonal_shift.config.enabled") != "true": return None      # 먼저 켜 둬야 해요
    if method == "POST": k = f"shift-{len(shifted) + 1:08d}"; shifted[k] = zone[body["awayFrom"]]; said = dict(zonalShiftId=k, status="ACTIVE", awayFrom=body["awayFrom"], resourceIdentifier=body["resourceIdentifier"], comment=body["comment"], startTime=now, expiryTime=now + 1800)
    elif method == "DELETE": k = path.rsplit("/", 1)[1]; z = shifted.pop(k); said = dict(zonalShiftId=k, status="CANCELED", awayFrom=next(i for i, n in zone.items() if n == z), resourceIdentifier="-", comment="-", startTime=now, expiryTime=now)
    else: said = dict(items=[])
    build(); return json.dumps(said).encode()


def world():
    space("world", forward=True)
    for i, (n, a) in enumerate(GUESTS.items()):
        space(n); wire("world", n, n, "eth0")
        ip(n, f"addr add {a}/32 dev eth0", f"route add 169.254.{100 + i}.1 dev eth0", f"route add default via 169.254.{100 + i}.1 src {a}")
        ip("world", f"addr add 169.254.{100 + i}.1/32 dev {n}", f"route add {a}/32 dev {n}")
        ports_ = {"pay": ["443", "80"], "s3": ["443", "80"], "secrets": ["443", "80"]}.get(n, ["8000"])
        subprocess.Popen(["ip", "netns", "exec", n, "python3", f"{HERE}/serve.py", n, *ports_], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


READ = ("Describe", "Get", "List", "Search")


class Middle:
    """흉내 서버 앞에서, 무엇을 바꾸는 명령이 끝날 때마다 네트워크를 다시 맞춰요"""
    def __init__(self, app): self.app = app

    def __call__(self, env, start):
        path = env["PATH_INFO"]
        if path.startswith("/_cloud/"):
            q = {k: v[0] for k, v in parse_qs(env.get("QUERY_STRING", "")).items()}
            try: body = {"flows": flows, "why": why, "clear": clear, "ids": ids, "az": az, "far": far, "ena": ena, "speed": speed, "dx": dx, "app": serving, "sick": sick, "alb_log": alb_log, "waf_log": waf_log, "tunnel": tunnel, "build": lambda: build() or ""}[path[8:]](**q)
            except Exception as e: body = f"실패: {e!r}\n"
            start("200 OK", [("Content-Type", "text/plain; charset=utf-8")]); return [body.encode()]
        data = env["wsgi.input"].read(int(env.get("CONTENT_LENGTH") or 0))
        if path.startswith("/zonalshifts"):
            out = zonal_shift(env["REQUEST_METHOD"], path, json.loads(data or b"{}")); start("200 OK" if out else "400 Bad Request", [("Content-Type", "application/json")] + ([] if out else [("x-amzn-errortype", "ValidationException")])); return [out or b'{"message": "The resource is not enabled for zonal shift."}']
        import io
        env["wsgi.input"] = io.BytesIO(data)
        out = b"".join(self.app(env, start))
        action = parse_qs(data.decode("utf-8", "replace")).get("Action", [""])[0] or env.get("HTTP_X_AMZ_TARGET", "").rpartition(".")[2]
        if action and not action.startswith(READ) and "moto-quiet" not in env.get("HTTP_USER_AGENT", ""):
            try: build()
            except Exception as e: print("build 실패:", repr(e), file=sys.stderr, flush=True)
        return [out]


if __name__ == "__main__":
    logging.getLogger("werkzeug").setLevel(logging.ERROR)
    sh("mount", "-o", "remount,rw", "/proc/sys", ok=True); match_aws(); world()
    app = Middle(DomainDispatcherApplication(create_backend_app))
    make_server("127.0.0.1", 5000, app, threaded=True).serve_forever()
