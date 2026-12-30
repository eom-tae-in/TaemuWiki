"""27-07부터: 다른 팀의 VPC 하나를 만들어요.   python3 team.py stats 10.1.0.0/16
서브넷 하나(stats-a), 라우팅 테이블(stats-rt), 보안 그룹(stats-sg: 10.0.0.0/8에서 온 것을 모두 허락), 80번을 여는 서버 하나(stats-1)."""
import ipaddress
import sys

import boto3

name, cidr = sys.argv[1], sys.argv[2]
c = boto3.client("ec2", endpoint_url="http://127.0.0.1:5000")
tags = lambda kind, n, **more: [{"ResourceType": kind, "Tags": [{"Key": k, "Value": v} for k, v in {"Name": n, **more}.items()]}]
vpc = c.create_vpc(CidrBlock=cidr, TagSpecifications=tags("vpc", name))["Vpc"]["VpcId"]
small = str(next(ipaddress.ip_network(cidr).subnets(new_prefix=24)))
net = c.create_subnet(VpcId=vpc, CidrBlock=small, AvailabilityZone="ap-northeast-2a", TagSpecifications=tags("subnet", f"{name}-a"))["Subnet"]["SubnetId"]
table = c.create_route_table(VpcId=vpc, TagSpecifications=tags("route-table", f"{name}-rt"))["RouteTable"]["RouteTableId"]
c.associate_route_table(RouteTableId=table, SubnetId=net)
group = c.create_security_group(GroupName=f"{name}-sg", Description=name, VpcId=vpc)["GroupId"]
c.authorize_security_group_ingress(GroupId=group, IpProtocol="-1", CidrIp="10.0.0.0/8")
card = c.create_network_interface(SubnetId=net, Groups=[group], TagSpecifications=tags("network-interface", f"{name}-1", Serve="80"))["NetworkInterface"]
print(f"{name}: {cidr}, 서버 {name}-1은 {card['PrivateIpAddress']}")
