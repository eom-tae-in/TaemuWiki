"""27-07 VPC Peering과 Transit Gateway. 결과는 _examples/27-01에서 2026-12-25에 본 것이에요."""
import math
from netfig import Net

f = Net("27-07", "대표", "직접 이은 둘만 통해요", 0, "상점과 통계, 통계와 도구를 이었지만 상점에서 도구로는 못 가요")
for x, name, ip, tone in ((24, "상점", "10.0.0.0/16", "main"), (270, "통계", "10.1.0.0/16", "shared"), (516, "도구", "10.2.0.0/16", "good")): f.box(x, 84, 180, 60, name, sub=ip, tone=tone, size=16)
for x in (208, 454): f.arrow(x, 114, x + 58, 114, tone="good"); f.text(x + 29, 102, "피어링", 13, "good", True, "middle")
f.line(114, 190, 600, 190, "bad", dashed=True); f.text(360, 180, "못 가요", 15, "bad", True, "middle")
f.line(114, 148, 114, 190, "bad", dashed=True); f.line(606, 190, 606, 148, "bad", dashed=True)
f.done()

f = Net("27-07", "선의_수", "VPC 여섯 개를 모두 이으면", 0, "피어링은 짝마다 하나라 15개, Transit Gateway는 VPC마다 하나라 6개예요")
def ring(cx, cy, r): return [(cx + r * math.cos(math.radians(60 * i - 90)), cy + r * math.sin(math.radians(60 * i - 90))) for i in range(6)]
for cx, title, tone in ((190, "피어링 15개", "bad"), (530, "Transit Gateway 6개", "good")):
    f.text(cx, 82, title, 15, tone, True, "middle"); p = ring(cx, 200, 88)
    for i, (x, y) in enumerate(p):
        if tone == "good": f.line(cx, 200, x, y, "good", width=2)
        else: [f.line(x, y, *q, "bad", width=1.5) for q in p[i + 1:]]
    for x, y in p: f.box(x - 24, y - 15, 48, 30, "VPC", tone="main", size=13)
    if tone == "good": f.box(cx - 28, 184, 56, 32, "TGW", tone="shared", size=14)
f.done()

f = Net("27-07", "두_테이블", "두 번 길을 찾아요", 0, "VPC의 테이블이 Transit Gateway까지, Transit Gateway의 테이블이 상대 VPC까지 데려가요")
f.box(24, 104, 130, 56, "상점의 앱", tone="main", size=15); f.box(284, 104, 150, 56, "Transit Gateway", tone="shared", size=15); f.box(566, 104, 130, 56, "통계 서버", tone="good", size=15)
f.arrow(158, 132, 280, 132, tone="main"); f.arrow(438, 132, 562, 132, tone="shared")
f.text(219, 96, "10.0.0.0/8", 13, "main", True, "middle"); f.text(219, 176, "VPC의 테이블", 13, "main", False, "middle")
f.text(500, 96, "10.1.0.0/16", 13, "shared", True, "middle"); f.text(500, 176, "TGW의 테이블", 13, "shared", False, "middle")
f.done()
