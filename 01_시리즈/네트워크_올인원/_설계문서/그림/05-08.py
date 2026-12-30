"""05-08 TTL과 ICMP. 라우터가 두 대인 _examples/05-01의 네트워크예요."""
from netfig import Net

XS = {"PC": 24, "r1": 228, "r2": 422, "서버": 616}
def nodes(f, y=66):
    for n, t in (("PC", "main"), ("r1", "rest"), ("r2", "rest"), ("서버", "good")): f.box(XS[n], y, 80, 44, n, tone=t, size=17)

f = Net("05-08", "대표", "TTL이 끝난 곳이 답해요", 0, "TTL 1은 r1에서, TTL 2는 r2에서 끝나 시간 초과가 돌아오고 TTL 3은 서버에 닿아요")
nodes(f)
for y, n, to, t in ((146, 1, "r1", "shared"), (192, 2, "r2", "shared"), (238, 3, "서버", "good")):
    f.text(24, y + 5, f"TTL {n}", 16, "plain", True); f.arrow(92, y, XS[to] + 26, y, "", tone=t)
    f.dot(XS[to] + 36, y, 7, t)
    if to != "서버": f.text(XS[to] + 54, y + 5, f"{to}의 시간 초과", 15, t, True)
f.done()

f = Net("05-08", "루프", "서로에게 넘기면 0이 될 때까지 돌아요", 0, "r1과 r2가 같은 패킷을 서로에게 넘기며 TTL이 63, 62, 61로 줄고 0이 되면 버려져요")
f.box(120, 84, 110, 80, "r1", tone="rest", size=18); f.box(490, 84, 110, 80, "r2", tone="rest", size=18)
f.arrow(234, 106, 486, 106, "", tone="shared"); f.arrow(486, 142, 234, 142, "", tone="shared")
f.text(360, 96, "63 … 61 … 59", 15, "shared", True, "middle"); f.text(360, 164, "62 … 60 … 58", 15, "shared", True, "middle")
f.text(360, 200, "0이 되면 버림", 16, "bad", True, "middle")
f.done()

f = Net("05-08", "오류안", "ICMP 오류의 구조", 0, "새 IP 헤더 20바이트, ICMP 헤더 8바이트 뒤에 문제가 된 패킷의 IP 헤더 20바이트와 그 뒤 8바이트가 들어 있어요")
x = 24; k = 12
for n, say, t in ((20, "IP 헤더", "rest"), (8, "ICMP", "main"), (20, "원래 IP 헤더", "shared"), (8, "앞 8바이트", "shared")):
    f.box(x, 72, n * k - 4, 54, say, f"{n}바이트" if n == 20 else "", tone=t, size=15); x += n * k
f.text(360, 152, "문제가 된 패킷의 앞부분", 15, "shared", True)
f.done()

f = Net("05-08", "왕복", "가는 TTL과 오는 TTL은 따로예요", 0, "요청은 64로 출발해 r1에서 63, r2에서 62가 되고 답도 64로 출발해 62로 도착해요")
nodes(f)
P = [("PC", "r1"), ("r1", "r2"), ("r2", "서버")]
for i, (a, b) in enumerate(P):
    f.arrow(XS[a] + 40, 146, XS[b] + 38, 146, "", tone="main"); f.text((XS[a] + XS[b]) / 2 + 40, 138, str(64 - i), 16, "main", True, "middle")
    f.arrow(XS[b] + 40, 204, XS[a] + 42, 204, "", tone="good"); f.text((XS[a] + XS[b]) / 2 + 40, 196, str(62 + i), 16, "good", True, "middle")
f.text(24, 172, "요청", 14, "main", True); f.text(696, 172, "답", 14, "good", True, "end")
f.done()
