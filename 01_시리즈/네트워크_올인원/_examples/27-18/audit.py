#!/usr/bin/env python3
"""설계의 약속 여섯 가지가 지켜졌는지 계정을 읽어서 확인해요. 읽기만 하고 아무것도 바꾸지 않아요.   audit.py shop
서브넷의 이름이 data-로 시작하면 데이터 층, app-로 시작하면 앱 층으로 봐요."""
import sys
import boto3

ec2, elb = boto3.client("ec2"), boto3.client("elbv2")
VPC = ec2.describe_vpcs(Filters=[{"Name": "tag:Name", "Values": [sys.argv[1]]}])["Vpcs"][0]["VpcId"]
mine = [{"Name": "vpc-id", "Values": [VPC]}]


def name(x): return next((t["Value"] for t in x.get("Tags") or x.get("TagSet") or [] if t["Key"] == "Name"), "")


subnets = {s["SubnetId"]: s for s in ec2.describe_subnets(Filters=mine)["Subnets"]}
zone = {i: s["AvailabilityZone"] for i, s in subnets.items()}
tables = {a["SubnetId"]: t for t in ec2.describe_route_tables(Filters=mine)["RouteTables"] for a in t["Associations"] if "SubnetId" in a}
nats = {n["NatGatewayId"]: n for n in ec2.describe_nat_gateways()["NatGateways"] if n["State"] == "available"}
cards = ec2.describe_network_interfaces(Filters=mine)["NetworkInterfaces"]
groups = {g["GroupId"]: g for g in ec2.describe_security_groups(Filters=mine)["SecurityGroups"]}
lbs = [b for b in elb.describe_load_balancers()["LoadBalancers"] if b["VpcId"] == VPC]


def layer(kind): return [i for i, s in subnets.items() if name(s).startswith(kind + "-")]
def out(subnet): return next((r for r in tables[subnet]["Routes"] if r.get("DestinationCidrBlock") == "0.0.0.0/0"), {})
def at(ip): return next((zone[c["SubnetId"]] for c in cards if c["PrivateIpAddress"] == ip), None)


def data_is_closed(): return [f"{name(subnets[s])}에 인터넷으로 가는 길" for s in layer("data") if out(s)]


def only_lb_is_open():
    wide = {g for g, x in groups.items() for p in x["IpPermissions"] for r in p["IpRanges"] if r["CidrIp"] == "0.0.0.0/0"}
    return sorted({f"{name(c)}의 {groups[g['GroupId']]['GroupName']}" for c in cards if name(subnets[c["SubnetId"]])[:3] != "pub" for g in c["Groups"] if g["GroupId"] in wide})


def lb_two_zones(): return [f"{b['LoadBalancerName']}: {len(b['AvailabilityZones'])}곳" for b in lbs if len(b["AvailabilityZones"]) < 2]


def targets_two_zones():
    bad = []
    for g in elb.describe_target_groups()["TargetGroups"]:
        where = {at(t["Target"]["Id"]) for t in elb.describe_target_health(TargetGroupArn=g["TargetGroupArn"])["TargetHealthDescriptions"]}
        if len(where) < 2: bad.append(f"{g['TargetGroupName']}의 대상이 {len(where)}곳에만")
    return bad


def nat_same_zone():
    bad = []
    for s in layer("app"):                   # 이름이 app-로 시작하는 서브넷
        nat = out(s).get("NatGatewayId")     # 0.0.0.0/0이 가는 곳
        if nat in nats and zone[nats[nat]["SubnetId"]] != zone[s]:
            bad.append(f"{name(subnets[s])}가 {name(nats[nat])}로")
    return bad


def s3_door():
    have = {t for e in ec2.describe_vpc_endpoints()["VpcEndpoints"] if e["VpcId"] == VPC and e["ServiceName"].endswith(".s3") for t in e.get("RouteTableIds", [])}
    return [f"{name(tables[s])}에 없음" for s in layer("app") if tables[s]["RouteTableId"] not in have]


fail = 0
for what, check in (("데이터 층에는 인터넷 길이 없다", data_is_closed), ("아무나에게 열린 문은 로드밸런서뿐이다", only_lb_is_open), ("로드밸런서가 AZ 둘 이상에 있다", lb_two_zones),
                    ("대상이 AZ 둘 이상에 있다", targets_two_zones), ("앱은 같은 AZ의 NAT로 나간다", nat_same_zone), ("앱의 테이블에 S3의 문이 있다", s3_door)):
    bad = check(); fail += bool(bad)
    print(f"{'고칠 것' if bad else '통과   '}  {what}{': ' + ', '.join(bad) if bad else ''}")
print(f"고칠 것 {fail}개"); sys.exit(bool(fail))
