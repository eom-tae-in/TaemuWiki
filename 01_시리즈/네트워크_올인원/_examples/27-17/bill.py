"""흐름 로그의 바이트를 지나온 길마다 모아서, 서울 리전의 값(2026-12-16의 요금 파일)을 곱해요.   flows | bill.py
같은 일을 100만 번 할 때의 값이에요. 1GB는 1,000MB로 세고, 매달 무료인 양과 많이 쓰면 싸지는 구간은 넣지 않아요."""
import collections, ipaddress, sys
import boto3

PRICE = {"같은 AZ": 0, "AZ를 건넘(양쪽 더해서)": 0.02, "NAT Gateway의 처리": 0.059, "인터넷으로 나감": 0.126, "인터넷에서 들어옴": 0, "S3(같은 리전)": 0}
S3 = "192.0.2.200"

ec2 = boto3.client("ec2")
az = {s["CidrBlock"]: s["AvailabilityZone"][-1] for s in ec2.describe_subnets()["Subnets"] if s["CidrBlock"].startswith("10.")}
nats = {n["NatGatewayAddresses"][0]["PrivateIp"] for n in ec2.describe_nat_gateways()["NatGateways"] if n["State"] == "available"}


def zone(ip): return next((z for net, z in az.items() if ipaddress.ip_address(ip) in ipaddress.ip_network(net)), None)


rows = [line.split() for line in sys.stdin if " ACCEPT " in line]
nat_card = {r[2]: ip for r in rows for ip in nats if ip in (r[3], r[4])}      # 어느 카드가 NAT Gateway인지
seen, total = set(), collections.Counter()
for r in rows:
    card, src, dst, size = r[2], r[3], r[4], int(r[9])
    inside = [ip for ip in (src, dst) if zone(ip)]
    if card in nat_card and nat_card[card] in (src, dst):                     # NAT Gateway의 바깥쪽. 오간 양이 모두 처리한 양이에요
        total["NAT Gateway의 처리"] += size
        total["S3(같은 리전)" if S3 in (src, dst) else "인터넷으로 나감" if zone(src) else "인터넷에서 들어옴"] += size
    elif card in nat_card:                                                    # NAT Gateway의 안쪽. 앱과 AZ가 다르면 여기서 건너요
        total["같은 AZ" if zone(inside[0]) == zone(nat_card[card]) else "AZ를 건넘(양쪽 더해서)"] += size
    elif len(inside) == 2:                                                    # VPC 안. 양쪽 카드에 적히니 한 번만 세요
        if tuple(r[3:7]) in seen: continue
        seen.add(tuple(r[3:7])); total["같은 AZ" if zone(src) == zone(dst) else "AZ를 건넘(양쪽 더해서)"] += size
    elif S3 in (src, dst) and not any(S3 in x[3:5] and x[2] in nat_card for x in rows): total["S3(같은 리전)"] += size

for way in PRICE:
    if total[way]: print(f"{total[way] / 1e6:5.2f}MB × {PRICE[way]:5.3f} = {total[way] / 1e6 * PRICE[way] * 1000:6.1f}달러  {way}")
print(f"100만 번이면 {sum(total[w] / 1e6 * PRICE[w] * 1000 for w in PRICE):.0f}달러")
