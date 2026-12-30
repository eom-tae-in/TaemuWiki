"""05-01 IP의 역할. TTL은 15절 실습에서 잡은 값이에요."""
from netfig import Net

f = Net("05-01", "대표", "가운데는 옮기기만, 확인은 양 끝에서", 0, "가운데 라우터는 패킷을 옮기기만 하고 버릴 수도 있으며, 도착 확인은 양 끝의 TCP가 해요")
f.box(24, 80, 130, 56, "TCP", "도착 확인", tone="good", size=16); f.box(566, 80, 130, 56, "TCP", "도착 확인", tone="good", size=16)
f.line(156, 108, 564, 108, "good", True); f.text(360, 98, "답이 없으면 다시 보냄", 14, "good", True, "middle")
for x, n in ((24, "IP"), (205, "라우터"), (386, "라우터"), (566, "IP")): f.box(x, 160, 130, 56, n, tone="main" if n == "IP" else "plain", size=16)
f.arrow(156, 188, 203, 188, tone="main"); f.arrow(337, 188, 384, 188, tone="main"); f.arrow(518, 188, 564, 188, tone="main")
f.arrow(451, 218, 451, 252, tone="bad"); f.text(462, 246, "버릴 수 있음", 14, "bad", True)
f.done()

f = Net("05-01", "공통층", "IP는 아래에 조금만 바라요", 0, "TCP와 QUIC은 IP 위에, Ethernet, Wi-Fi, 위성, VXLAN은 IP 아래에 있어요")
for i, n in enumerate(("TCP", "UDP", "QUIC")): f.box(24 + i * 226, 76, 220, 44, n, tone="good", size=16)
f.box(24, 128, 672, 52, "IP: 이만한 덩어리를 옆 장비로 옮겨 달라", tone="main", size=17)
for i, n in enumerate(("Ethernet", "Wi-Fi", "위성", "VXLAN")): f.box(24 + i * 169.5, 188, 163.5, 44, n, tone="rest", size=16)
f.done()

f = Net("05-01", "계단", "라우터는 IP까지만 올라가요", 0, "PC와 서버는 애플리케이션까지, 라우터는 IP까지만 처리해요")
for x, n, top in ((24, "PC", 0), (270, "라우터", 2), (516, "서버", 0)):
    for i, (l, t) in enumerate((("애플리케이션", "plan"), ("TCP", "good"), ("IP", "main"), ("Ethernet", "rest"))):
        if i >= top: f.box(x, 76 + i * 46, 180, 40, l, tone=t, size=15)
    f.text(x + 90, 284, n, 16, "plain", True, "middle")
f.arrow(206, 234, 268, 234, tone="rest"); f.arrow(452, 234, 514, 234, tone="rest")
f.done()
