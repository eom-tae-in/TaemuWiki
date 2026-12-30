"""01-04 네트워크의 규모와 물리 구조. 실습 결과는 _examples/01-04에서 2026-12-23에 본 것이에요."""
from netfig import Net

f = Net("01-04", "대표", "주인이 다른 네트워크를 차례로 지나요", 0, "집, 통신사, 교환 지점, 데이터센터를 차례로 지나고 고칠 수 있는 사람이 구간마다 달라요")
for i, (a, b, tone) in enumerate((("집", "내가", "main"), ("통신사", "통신사가", "shared"), ("교환 지점", "운영 기관이", "plan"), ("데이터센터", "클라우드가", "good"))):
    f.box(24 + i * 176, 82, 144, 62, a, tone=tone, size=17); f.text(96 + i * 176, 172, b, 15, tone, True, "middle"); f.text(96 + i * 176, 194, "고쳐요", 14, "rest", False, "middle")
    if i: f.arrow(170 + (i - 1) * 176, 113, 198 + (i - 1) * 176, 113, tone="rest")
f.done()

f = Net("01-04", "모양", "어디가 끊기면 누가 멈추나요", 0, "스타는 가운데가 멈추면 모두 멈추고, 풀 메시는 우회로가 많고, 리프-스파인은 위 스위치가 여럿이라 하나가 멈춰도 돼요")
for x, t, tone in ((24, "스타", "main"), (258, "풀 메시", "shared"), (492, "리프-스파인", "good")): f.panel(x, 66, 204, 180, t, tone)
for a, b in ((56, 118), (196, 118), (56, 214), (196, 214)): f.line(126, 166, a, b, "main")
for a, b in ((56, 118), (196, 118), (56, 214), (196, 214)): f.box(a - 18, b - 14, 36, 28, "", tone="rest")
f.box(96, 146, 60, 40, "공유기", tone="main", size=13)
P4 = ((296, 122), (424, 122), (296, 212), (424, 212))
for i in range(4):
    for j in range(i): f.line(*P4[i], *P4[j], "shared")
for a, b in P4: f.box(a - 20, b - 15, 40, 30, "", tone="shared")
for a in (550, 638):
    for b in (524, 594, 664): f.line(a, 130, b, 200, "good")
for a in (550, 638): f.box(a - 36, 104, 72, 30, "스파인", tone="good", size=13)
for b in (524, 594, 664): f.box(b - 26, 198, 52, 30, "리프", tone="plain", size=13)
f.done()

f = Net("01-04", "트랜짓", "누구에게 어디까지 갈 수 있나요", 0, "트랜짓을 사면 인터넷 전체로 가고, 피어링은 상대와 그 고객까지만 가요")
f.box(24, 116, 120, 64, "우리 ISP", tone="main", size=16)
f.box(262, 72, 150, 56, "상위 사업자", tone="shared", size=16); f.box(262, 172, 150, 56, "피어", tone="good", size=16)
f.box(546, 72, 150, 56, "인터넷 전체", tone="shared", size=16); f.box(546, 172, 150, 56, "피어의 고객", tone="good", size=16)
f.arrow(146, 136, 260, 104, "트랜짓", tone="shared"); f.arrow(146, 162, 260, 196, "피어링", tone="good"); f.arrow(414, 100, 544, 100, tone="shared"); f.arrow(414, 200, 544, 200, tone="good")
f.done()

f = Net("01-04", "IX", "가까운 곳은 가까이에서 만나요", 0, "교환 지점이 없으면 상위 사업자까지 돌아가고, 있으면 같은 도시에서 바로 넘겨요")
f.panel(24, 66, 326, 178, "없으면", "bad"); f.panel(370, 66, 326, 178, "있으면", "good")
f.box(118, 98, 140, 44, "먼 상위 사업자", tone="rest", size=14); f.box(42, 184, 100, 44, "ISP A", tone="main", size=15); f.box(232, 184, 100, 44, "ISP B", tone="main", size=15)
f.arrow(92, 182, 150, 144, tone="bad"); f.arrow(226, 144, 282, 182, tone="bad")
f.box(388, 184, 90, 44, "ISP A", tone="main", size=15); f.box(588, 184, 90, 44, "ISP B", tone="main", size=15); f.box(506, 184, 54, 44, "IX", tone="good", size=15)
f.arrow(480, 206, 504, 206, tone="good"); f.arrow(562, 206, 586, 206, tone="good")
f.done()

f = Net("01-04", "거리", "빛으로도 이만큼 걸려요", 0, "광섬유 왕복이 가용 영역 사이 0.5ms, 서울에서 부산 3.9ms, 태평양 98ms예요")
f.bars(72, [("영역 사이 50km", 0.5, "0.5ms", "good"), ("서울에서 부산", 3.9, "3.9ms", "main"), ("태평양 횡단", 98, "98ms", "bad")], most=98, x=160, w=440, h=34, gap=14)
f.done()

f = Net("01-04", "실습", "상자로 만든 작은 인터넷", 0, "PC에서 집 공유기, 통신사 라우터를 지나 서버에 닿아요")
for i, (a, b, tone) in enumerate((("PC", "172.28.4.10", "main"), ("집 공유기", "172.28.4.2", "shared"), ("통신사", "172.28.5.3", "shared"), ("서버", "172.28.6.20", "good"))):
    f.box(24 + i * 176, 82, 144, 66, a, b, tone=tone, size=16)
    if i: f.arrow(170 + (i - 1) * 176, 115, 198 + (i - 1) * 176, 115, tone="rest")
f.done()
