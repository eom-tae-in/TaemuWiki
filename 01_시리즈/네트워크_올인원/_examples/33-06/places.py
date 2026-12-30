"""33-06: 싱가포르에 출장 간 직원(staff), 서울의 회사(hq)와 그 안의 사무실(office), 중개소 둘(edge-a 싱가포르, edge-b 도쿄),
인터넷에 있는 업무용 서비스(saas). 컨테이너 하나 안에 만들어요. 왕복 시간은 견주려고 정한 값이에요."""
import os, subprocess, time
HERE = os.path.dirname(os.path.abspath(__file__))
ADDR = {"staff": "203.0.113.10", "hq": "198.51.100.1", "edge-a": "192.0.2.11", "edge-b": "192.0.2.12", "saas": "192.0.2.80"}
LINKS = {("staff", "edge-a"): 6, ("staff", "edge-b"): 70, ("staff", "hq"): 80, ("staff", "saas"): 6, ("edge-a", "hq"): 75,
         ("edge-b", "hq"): 35, ("edge-a", "saas"): 4, ("edge-b", "saas"): 70, ("hq", "saas"): 75}
KEY = "00112233445566778899aabbccddeeff01020304"                       # 연습용 터널 열쇠

def sh(line): subprocess.run(line, shell=True, check=True, stderr=subprocess.DEVNULL, stdout=subprocess.DEVNULL)
def go(where, *cmd): subprocess.Popen(["ip", "netns", "exec", where, *cmd])

for n, a in ADDR.items(): sh(f"ip netns add {n} && ip -n {n} link set lo up && ip -n {n} addr add {a}/32 dev lo")
for (a, b), ms in LINKS.items():
    mid = f"{a}-{b}"[:14]; sh(f"ip netns add {mid}"); open(f"/run/{mid}", "w").write(str(ms))
    for end, other, card in ((a, b, "west"), (b, a, "east")):
        sh(f"ip link add to-{other} netns {end} type veth peer name {card} netns {mid}")
        sh(f"ip netns exec {end} ethtool -K to-{other} tx off gso off tso off; ip -n {mid} link set {card} up; ip -n {end} link set to-{other} up")
        sh(f"ip -n {end} route add {ADDR[other]}/32 dev to-{other} src {ADDR[end]} metric 50")
    go(mid, "python3", f"{HERE}/../27-01/late.py", f"/run/{mid}")

# 사무실: 회사 방화벽 뒤의 10.0.10.0/24. 앱 셋, DB, 프린터, 카메라가 있어요
sh("ip netns add office && ip link add in netns hq type veth peer name eth0 netns office && ip -n office link set lo up && ip -n office link set eth0 up && ip -n hq link set in up")
sh("ip -n hq addr add 10.0.10.1/24 dev in && ip -n office addr add 10.0.10.5/24 dev eth0 && ip -n office route add default via 10.0.10.1")
for i in (20, 30, 40, 50, 60, 70): sh(f"ip -n office addr add 10.0.10.{i}/24 dev eth0")
sh("ip netns exec hq sysctl -qw net.ipv4.ip_forward=1")
subprocess.run(["ip", "netns", "exec", "hq", "nft", "-f", "-"], check=True, text=True, input="""table ip nat {
  chain post { type nat hook postrouting priority 100;
    oifname != "in" ip saddr 10.0.0.0/16 snat to 198.51.100.1
    oifname "in" ip saddr 10.0.99.0/24 masquerade
  }
}
""")
go("office", "python3", f"{HERE}/office.py"); go("saas", "python3", f"{HERE}/office.py", "saas")
for e in ("edge-a", "edge-b"): go(e, "python3", f"{HERE}/broker.py", "edge", e)
go("hq", "python3", f"{HERE}/office.py", "vpn")
for me, dev, inside in (("staff", "vpn", "10.0.99.10/32"), ("hq", "vpn", "10.0.99.1/32")): open(f"/run/{me}.ways", "w").write(inside + "\n")
time.sleep(10**9)
