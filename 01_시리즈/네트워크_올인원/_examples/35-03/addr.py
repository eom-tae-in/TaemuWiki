"""주소를 풀어 읽고, 서브넷 문제를 내요. Python 3.9 이상, 바깥으로 아무것도 안 보내요.

  python3 addr.py 10.0.10.87/20      그 주소의 네트워크, 브로드캐스트, 쓸 수 있는 범위, 종류
  python3 addr.py fd00:1::7          IPv6도 돼요
  python3 addr.py 문제 5             문제 다섯 개. 답을 넣고 Enter
  python3 addr.py 문제 3 씨앗7       같은 씨앗이면 늘 같은 문제
"""
import ipaddress
import random
import sys

KINDS = [("127.0.0.0/8", "루프백(나 자신)"), ("169.254.169.254/32", "클라우드의 메타데이터(링크 로컬)"), ("169.254.0.0/16", "링크 로컬(DHCP를 못 받은 때)"),
         ("10.0.0.0/8", "사설"), ("172.16.0.0/12", "사설"), ("192.168.0.0/16", "사설"), ("100.64.0.0/10", "공유 주소(통신사 안)"),
         ("192.0.2.0/24", "문서용"), ("198.51.100.0/24", "문서용"), ("203.0.113.0/24", "문서용"), ("198.18.0.0/15", "성능 시험용"),
         ("224.0.0.0/4", "멀티캐스트"), ("255.255.255.255/32", "제한된 브로드캐스트"), ("240.0.0.0/4", "예약"), ("0.0.0.0/8", "이 네트워크"),
         ("::1/128", "루프백(나 자신)"), ("::/128", "정하지 않음"), ("fe80::/10", "링크 로컬"), ("fc00::/7", "사설(ULA)"), ("ff00::/8", "멀티캐스트"),
         ("2001:db8::/32", "문서용"), ("3fff::/20", "문서용"), ("64:ff9b::/96", "NAT64"), ("2000::/3", "공인")]


def kind(ip):
    for net, name in KINDS:
        net = ipaddress.ip_network(net)
        if ip.version == net.version and ip in net:
            return name
    return "공인" if ip.version == 4 else "그 밖"


def usable(net):
    """기계에 줄 수 있는 범위. /31은 두 끝을 잇는 선에서 둘 다 쓰고, /32는 하나예요."""
    if net.version == 6 or net.prefixlen >= 31:
        return net[0], net[-1], net.num_addresses
    return net[1], net[-2], net.num_addresses - 2


def read(text):
    face = ipaddress.ip_interface(text)
    net = face.network
    print(f"종류          {kind(face.ip)}")
    if "/" not in text:
        return
    first, last, n = usable(net)
    print(f"네트워크      {net}")
    if net.version == 4:
        print(f"마스크        {net.netmask}")
        print(f"이진수        {' '.join(f'{b:08b}' for b in face.ip.packed)}")
        print(f"              {'^' * (net.prefixlen + (net.prefixlen - 1) // 8 if net.prefixlen else 0)} 앞의 {net.prefixlen}비트가 네트워크")
        if net.prefixlen < 31:
            print(f"브로드캐스트  {net.broadcast_address}")
    print(f"쓸 수 있는    {first} ~ {last} ({n:,}개)" if net.version == 4 else f"범위          {first} ~ {last}")
    if net.version == 4 and net.prefixlen <= 28 and kind(face.ip) == "사설" and net.prefixlen >= 16:
        print(f"AWS라면       {n - 3:,}개 (서브넷마다 다섯을 AWS가 써요)")


def ask(rand):
    p = rand.choice([20, 21, 22, 23, 25, 26, 27, 28])
    ip = ipaddress.ip_address(int(ipaddress.ip_address("10.0.0.0")) + rand.randrange(1, 2 ** 24))
    net = ipaddress.ip_interface(f"{ip}/{p}").network
    pick = rand.randrange(4)
    if pick == 0:
        return f"{ip}/{p}의 네트워크 주소는?", str(net[0]), f"블록 크기로 나눠요. 네트워크는 {net}이에요"
    if pick == 1:
        return f"{net}에서 기계에 줄 수 있는 주소는 몇 개?", str(net.num_addresses - 2), f"2의 {32 - p}제곱은 {net.num_addresses}, 처음과 끝을 빼요"
    if pick == 2:
        need = rand.choice([25, 50, 100, 200, 500, 1000])
        p = next(q for q in range(30, 0, -1) if 2 ** (32 - q) - 2 >= need)
        return f"기계 {need}대를 넣을 가장 작은 대역은? (예: /24)", f"/{p}", f"/{p}은 {2 ** (32 - p) - 2}대까지, /{p + 1}은 {2 ** (31 - p) - 2}대까지예요"
    other = net[-1] + rand.choice([-2, 3])
    return f"{net[5]}과 {other}은 /{p}에서 같은 네트워크? (네/아니요)", "네" if other in net else "아니요", f"{net[5]}의 네트워크는 {net}, 끝은 {net[-1]}이에요"


def quiz(count, seed=None):
    rand, right = random.Random(seed), 0
    for _ in range(count):
        question, answer, why = ask(rand)
        try:
            said = input(f"\n{question}\n> ").strip()
        except EOFError:
            print()
            break
        ok = said.replace(",", "") == answer
        right += ok
        print(("맞아요. " if ok else f"답은 {answer}. ") + why)
    print(f"\n{count}문제 가운데 {right}개 맞음")


if __name__ == "__main__":
    if len(sys.argv) > 1 and sys.argv[1] == "문제":
        quiz(int(sys.argv[2]) if len(sys.argv) > 2 else 5, *sys.argv[3:4])
    elif len(sys.argv) == 2:
        try:
            read(sys.argv[1])
        except ValueError as why:
            sys.exit(f"읽을 수 없는 주소예요: {why}")
    else:
        sys.exit(__doc__)
