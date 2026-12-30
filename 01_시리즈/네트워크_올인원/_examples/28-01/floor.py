"""PART 28의 작은 네트워크를 상자 안에 만들어요. 컴퓨터마다 네트워크 공간이 하나씩이고, 층을 넘는 패킷은 모두 fw를 지나요.

  guest, office, stranger ─ inet ─ fw ─ web(공개 층) / app(앱 층) / redis, db(데이터 층)
  mystery, pay ───────────┘                                                                     """
import os, subprocess, sys

HOSTS = {  # 이름: (주소, 붙는 곳, 게이트웨이, 여는 포트)
    "guest": ("203.0.113.10", "inet", "203.0.113.1", []), "stranger": ("203.0.113.66", "inet", "203.0.113.1", []), "office": ("203.0.113.200", "inet", "203.0.113.1", []),
    "mystery": ("192.0.2.66", "inet", "192.0.2.1", [443]), "pay": ("192.0.2.80", "inet", "192.0.2.1", [443]),
    "web": ("10.0.0.50", "fw", "10.0.0.1", [443, 22]), "app": ("10.0.10.87", "fw", "10.0.10.1", [8080, 9090, 22]),
    "redis": ("10.0.20.30", "fw", "10.0.20.1", [6379, 22]), "db": ("10.0.20.40", "fw", "10.0.20.1", [3306, 22])}
PUBLIC = {"web": "198.51.100.20", "app": "198.51.100.21", "redis": "198.51.100.22", "db": "198.51.100.23"}      # 바깥에서 부르는 주소. fw가 안쪽 주소로 바꿔요


def ip(*a): subprocess.run(["ip", *" ".join(a).split()], check=True)
def inside(ns, *cmd): subprocess.run(["ip", "netns", "exec", ns, *cmd], check=True)


subprocess.run(["mount", "-o", "remount,rw", "/proc/sys"], check=True)
for ns in ("inet", "fw", *HOSTS):
    ip("netns add", ns); ip("-n", ns, "link set lo up")
for r in ("inet", "fw"): inside(r, "sysctl", "-qw", "net.ipv4.ip_forward=1")
for r, gw in (("inet", "203.0.113.1"), ("inet", "192.0.2.1"), ("fw", "10.0.0.1"), ("fw", "10.0.10.1"), ("fw", "10.0.20.1")):
    br = {"203.0.113.1": "people", "192.0.2.1": "others", "10.0.0.1": "public", "10.0.10.1": "apps", "10.0.20.1": "data"}[gw]
    ip("-n", r, "link add", br, "type bridge"); ip("-n", r, "addr add", gw + "/24", "dev", br); ip("-n", r, "link set", br, "up")
for h, (addr, r, gw, _) in HOSTS.items():
    br = {"203.0.113.1": "people", "192.0.2.1": "others", "10.0.0.1": "public", "10.0.10.1": "apps", "10.0.20.1": "data"}[gw]
    ip("link add eth0 netns", h, "type veth peer name", "to-" + h, "netns", r)
    ip("-n", r, "link set", "to-" + h, "master", br, "up"); ip("-n", h, "link set eth0 up"); ip("-n", h, "addr add", addr + "/24 dev eth0"); ip("-n", h, "route add default via", gw)
    if r == "fw": inside(r, "sh", "-c", f"echo 1 > /sys/class/net/to-{h}/brport/isolated")                     # 같은 층끼리도 fw의 규칙을 지나게 해요
    os.makedirs("/etc/netns/" + h, exist_ok=True)
    names = {n: (a[0] if r == "fw" or n not in PUBLIC else PUBLIC[n]) for n, a in HOSTS.items()}
    open(f"/etc/netns/{h}/hosts", "w").write("127.0.0.1 localhost\n" + "".join(f"{a} {n}\n" for n, a in names.items()) + f"{names['web']} api.example.com\n")
ip("link add wan netns fw type veth peer name to-fw netns inet")
ip("-n fw addr add 198.51.100.2/24 dev wan"); ip("-n fw link set wan up"); ip("-n fw route add default via 198.51.100.1")
ip("-n inet addr add 198.51.100.1/24 dev to-fw"); ip("-n inet link set to-fw up")
for a in PUBLIC.values(): ip("-n fw addr add", a + "/32 dev wan")
inside("fw", "sysctl", "-qw", "net.ipv4.conf.data.proxy_arp_pvlan=1", "net.ipv4.neigh.data.proxy_delay=0", "net.ipv4.conf.all.send_redirects=0", "net.ipv4.conf.data.send_redirects=0")
nat = "".join(f"  iifname wan ip daddr {a} dnat to {HOSTS[h][0]}\n" for h, a in PUBLIC.items())
subprocess.run(["ip", "netns", "exec", "fw", "nft", "-f", "-"], input=f"table ip nat {{\n chain pre {{ type nat hook prerouting priority -100;\n{nat} }}\n chain post {{ type nat hook postrouting priority 100; oifname wan snat to 198.51.100.30; }}\n}}\n", text=True, check=True)
ip("-n fw addr add 198.51.100.30/32 dev wan")
for h, (*_, ports) in HOSTS.items():
    if ports: subprocess.Popen(["ip", "netns", "exec", h, "python3", "/ex/28-01/serve.py", h, *map(str, ports)], stderr=open("/run/serve.log", "a"))
open("/run/ready", "w").write("ok")
if len(sys.argv) == 1: subprocess.run(["sleep", "infinity"])
