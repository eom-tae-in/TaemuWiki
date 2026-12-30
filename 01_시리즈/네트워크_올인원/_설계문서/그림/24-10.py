"""24-10 Netfilter와 iptables와 nftables. 값은 _examples/24-10에서 2026-12-24에 본 것이에요(iptables 1.8.10)."""
from netfig import Net

f = Net("24-10", "대표", "패킷마다 지나는 검문소가 달라요", 0, "서버의 앱으로 온 것은 PREROUTING과 INPUT을, 컨테이너로 온 것은 PREROUTING, FORWARD, POSTROUTING을, 앱이 보낸 것은 OUTPUT과 POSTROUTING을 지나요")
f.text(24, 101, "서버의 앱으로", 15, "rest", True); f.text(24, 163, "컨테이너로", 15, "rest", True); f.text(24, 225, "앱이 보낸 것", 15, "rest", True)
X = {0: 138, 1: 286, 2: 428, 3: 584}
W = {0: 122, 1: 116, 2: 130, 3: 112}
def row(y, cells):
    last = None
    for i, t, tone in cells:
        f.box(X[i], y, W[i], 44, t, tone=tone, size=15)
        if last is not None: f.arrow(X[last] + W[last], y + 22, X[i], y + 22, tone="rest")
        last = i
row(74, [(0, "PREROUTING", "plan"), (1, "INPUT", "bad"), (3, "앱", "rest")])
row(136, [(0, "PREROUTING", "plan"), (1, "FORWARD", "bad"), (2, "POSTROUTING", "plan"), (3, "컨테이너", "rest")])
row(198, [(0, "앱", "rest"), (1, "OUTPUT", "bad"), (2, "POSTROUTING", "plan"), (3, "바깥", "rest")])
f.done()

f = Net("24-10", "순서", "처음 맞는 규칙 하나만 일해요", 0, "8080을 받는 규칙이 앞에 있으면 패킷 7개가 모두 거기서 끝나고, 뒤에 더한 막는 규칙은 0개예요")
f.grid(82, [("먼저 있던 규칙", [("8080 ACCEPT", "good"), ("7개", "main")]), ("나중에 더한 규칙", [("8080 DROP", "bad"), ("0개", "rest")])], ["하는 일", "맞은 패킷"], 180, 516, h=42)
f.done()

f = Net("24-10", "표_둘", "표가 둘이면 둘 다 지나야 해요", 0, "iptables의 표에서 받아도 다음 표에서 버리면 버려져요. 반대로 먼저 버리면 거기서 끝이에요")
for y, a, b, end, tone in [(74, ("받음", "good"), ("버림", "bad"), "못 들어와요", "bad"), (136, ("받음", "good"), ("받음", "good"), "들어와요", "good")]:
    f.box(24, y, 214, 44, "iptables의 표: " + a[0], tone=a[1], size=15); f.arrow(238, y + 22, 282, y + 22, tone="rest")
    f.box(282, y, 214, 44, "다른 nft 표: " + b[0], tone=b[1], size=15); f.arrow(496, y + 22, 540, y + 22, tone="rest"); f.text(554, y + 28, end, 16, tone, True)
f.done()
