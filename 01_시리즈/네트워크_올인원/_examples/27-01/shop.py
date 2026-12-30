#!/usr/bin/env python3
"""우리 서비스의 VPC(00-03의 주소 그대로)를 한 번에 만들어요. 명령으로 하나씩 만드는 것은 27-02와 27-03에서 해요."""
import boto3
from botocore.config import Config

quiet = boto3.client("ec2", config=Config(user_agent_extra="moto-quiet"))      # 만드는 동안에는 네트워크를 다시 맞추지 않아요
Z = "ap-northeast-2"


def named(kind, name, **more):
    return [{"ResourceType": kind, "Tags": [{"Key": "Name", "Value": name}] + [{"Key": k, "Value": v} for k, v in more.items()]}]


vpc = quiet.create_vpc(CidrBlock="10.0.0.0/16", TagSpecifications=named("vpc", "shop"))["Vpc"]["VpcId"]
sub = {}
for name, no in (("pub", 0), ("app", 10), ("data", 20)):
    for i, z in enumerate("ac"):
        sub[f"{name}-{z}"] = quiet.create_subnet(VpcId=vpc, CidrBlock=f"10.0.{no + i}.0/24", AvailabilityZone=Z + z,
                                                 TagSpecifications=named("subnet", f"{name}-{z}"))["Subnet"]["SubnetId"]

igw = quiet.create_internet_gateway(TagSpecifications=named("internet-gateway", "shop-igw"))["InternetGateway"]["InternetGatewayId"]
quiet.attach_internet_gateway(InternetGatewayId=igw, VpcId=vpc)


def eip(addr): return quiet.allocate_address(Domain="vpc", Address=addr)["AllocationId"]


nat = {z: quiet.create_nat_gateway(SubnetId=sub[f"pub-{z}"], AllocationId=eip(a), TagSpecifications=named("natgateway", f"nat-{z}"))["NatGateway"]["NatGatewayId"]
       for z, a in (("a", "198.51.100.30"), ("c", "198.51.100.31"))}


def table(name, subnets, **route):
    t = quiet.create_route_table(VpcId=vpc, TagSpecifications=named("route-table", name))["RouteTable"]["RouteTableId"]
    for s in subnets: quiet.associate_route_table(RouteTableId=t, SubnetId=sub[s])
    if route: quiet.create_route(RouteTableId=t, DestinationCidrBlock="0.0.0.0/0", **route)


table("pub-rt", ["pub-a", "pub-c"], GatewayId=igw)
table("app-a-rt", ["app-a"], NatGatewayId=nat["a"])
table("app-c-rt", ["app-c"], NatGatewayId=nat["c"])
table("data-rt", ["data-a", "data-c"])

sg = {}
for name, why in (("lb-sg", "인터넷에서 웹으로"), ("app-sg", "로드밸런서에서 앱으로"), ("data-sg", "앱에서 저장소로")):
    sg[name] = quiet.create_security_group(GroupName=name, Description=name, VpcId=vpc)["GroupId"]


def allow(to, port, group=None, cidr=None):
    p = {"IpProtocol": "tcp", "FromPort": port, "ToPort": port}
    p |= {"UserIdGroupPairs": [{"GroupId": sg[group]}]} if group else {"IpRanges": [{"CidrIp": cidr}]}
    quiet.authorize_security_group_ingress(GroupId=sg[to], IpPermissions=[p])


allow("lb-sg", 80, cidr="0.0.0.0/0"); allow("lb-sg", 443, cidr="0.0.0.0/0")
allow("app-sg", 8080, group="lb-sg")
allow("data-sg", 3306, group="app-sg"); allow("data-sg", 6379, group="app-sg")

APPS = "10.0.10.87:8080,10.0.11.87:8080"
for name, s, ip, group, serve, public in (
        ("lb-a", "pub-a", "10.0.0.50", "lb-sg", f"80>{APPS} 443>{APPS}", "198.51.100.20"),
        ("lb-c", "pub-c", "10.0.1.50", "lb-sg", f"80>{APPS} 443>{APPS}", "198.51.100.21"),
        ("app-a", "app-a", "10.0.10.87", "app-sg", "8080", None), ("app-c", "app-c", "10.0.11.87", "app-sg", "8080", None),
        ("redis", "data-a", "10.0.20.30", "data-sg", "6379", None),
        ("db", "data-a", "10.0.20.40", "data-sg", "3306", None), ("db-2", "data-c", "10.0.21.40", "data-sg", "3306", None)):
    e = quiet.create_network_interface(SubnetId=sub[s], PrivateIpAddress=ip, Groups=[sg[group]], Description=name,
                                       TagSpecifications=named("network-interface", name, Serve=serve))["NetworkInterface"]["NetworkInterfaceId"]
    if public: quiet.associate_address(AllocationId=eip(public), NetworkInterfaceId=e)

import urllib.request
urllib.request.urlopen("http://127.0.0.1:5000/_cloud/build").read()
