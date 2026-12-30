"""28-02 네트워크 분리와 DMZ. 주소와 닿는 문은 _examples/28-02에서 2026-12-25에 확인한 것이에요."""
from netfig import Net

f = Net("28-02", "대표", "인터넷과 안쪽 사이의 가운데 방", 0, "인터넷에서는 가운데 방의 443만 닿고, 가운데 방에서는 앱의 8080만 닿아요. 인터넷에서 안쪽으로 바로 가는 길은 없어요")
f.panel(24, 74, 170, 180, "인터넷", "rest"); f.box(44, 126, 130, 56, "손님", tone="rest")
f.panel(270, 74, 170, 180, "공개 층", "main"); f.box(290, 126, 130, 56, "web", sub="10.0.0.50", tone="main")
f.panel(516, 74, 180, 180, "안쪽", "good"); f.box(536, 112, 140, 52, "app", sub="10.0.10.87", tone="good"); f.box(536, 182, 140, 52, "db", sub="10.0.20.40", tone="shared")
f.arrow(176, 154, 288, 154, "443", tone="good"); f.arrow(422, 138, 534, 138, "8080", tone="good")
f.line(109, 254, 109, 292, "bad", width=2, dashed=True); f.line(109, 292, 606, 292, "bad", width=2, dashed=True); f.arrow(606, 292, 606, 258, "", tone="bad", dashed=True)
f.text(360, 316, "바로 가는 길은 없음", 14, "bad", True, "middle")
f.done()

f = Net("28-02", "한대두대", "방화벽 한 대와 두 대", 0, "한 대에 다리를 셋 달 수도 있고, 두 대 사이에 공개 층을 끼울 수도 있어요")
f.panel(24, 74, 326, 214, "한 대에 다리 셋", "main"); f.panel(370, 74, 326, 214, "두 대 사이에 끼우기", "good")
f.box(40, 122, 84, 44, "인터넷", tone="rest", size=14); f.box(152, 122, 74, 44, "방화벽", tone="bad", size=14); f.box(254, 122, 80, 44, "안쪽", tone="good", size=14); f.box(144, 220, 90, 44, "공개 층", tone="main", size=14)
f.line(124, 144, 152, 144, "main", width=2); f.line(226, 144, 254, 144, "main", width=2); f.line(189, 166, 189, 220, "main", width=2)
for x, w, t, c in ((382, 58, "인터넷", "rest"), (450, 50, "벽", "bad"), (510, 62, "공개 층", "main"), (582, 50, "벽", "bad"), (642, 46, "안쪽", "good")): f.box(x, 160, w, 48, t, tone=c, size=13)
for x in (440, 500, 572, 632): f.line(x, 184, x + 10, 184, "main", width=2)
f.done()

f = Net("28-02", "배스천", "배스천을 지나는 두 겹의 SSH", 0, "바깥 SSH는 노트북에서 배스천까지, 안쪽 SSH는 노트북에서 db까지 이어져요. 배스천은 안쪽 SSH의 내용을 못 봐요")
for x, n, s, t in ((24, "노트북", "열쇠는 여기에만", "main"), (285, "배스천", "10.0.0.60", "shared"), (546, "db", "10.0.20.40", "good")): f.box(x, 74, 150, 60, n, sub=s, tone=t)
for x in (99, 360, 621): f.line(x, 134, x, 262, "rest", width=1, dashed=True)
f.box(99, 158, 261, 40, "바깥 SSH", tone="shared"); f.box(99, 214, 522, 40, "안쪽 SSH", tone="good")
f.done()
