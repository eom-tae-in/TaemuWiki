"""30-17 장애 패킷 유실. 값은 _examples/30-16에서 2026-12-25에 잰 것이에요."""
from netfig import Net

f = Net("30-17", "대표", "네 갈래 가운데 하나가 고장", 300, "연결마다 한 갈래로만 가요. ping은 늘 같은 갈래로 가서 멀쩡하고, 연결은 넷 중 하나가 실패해요")
f.box(30, 140, 96, 60, "앱", tone="main")
f.box(590, 140, 100, 60, "결제사", tone="main")
for i, (t, tone) in enumerate([("ping 100번 됨", "good"), ("연결 됨", "good"), ("연결 10개 실패", "bad"), ("연결 됨", "good")]):
    y = 76 + i * 52
    f.box(230, y, 250, 36, t, tone=tone)
    f.line(126, 170, 230, y + 18, "bad" if tone == "bad" else "rest", width=2, dashed=(tone == "bad"))
    f.line(480, y + 18, 590, 170, "bad" if tone == "bad" else "rest", width=2, dashed=(tone == "bad"))
f.done()

f = Net("30-17", "세기", "다섯 곳에서 센 같은 패킷", 0, "통신사까지 1,000개, 그 다음 라우터에서 956개예요. 그 사이의 선에서 44개를 잃었어요")
xs = [24, 162, 300, 456, 594]
for x, n, t, tone in zip(xs, ["앱", "우리 라우터", "통신사", "먼 라우터", "결제사"], ["1,000", "1,000", "1,000", "956", "956"], ["good", "good", "good", "bad", "bad"]):
    f.box(x, 92, 102, 64, t, sub=n, tone=tone, size=18)
for a, b in ((126, 162), (264, 300), (558, 594)): f.arrow(a, 124, b, 124, "")
f.arrow(402, 124, 456, 124, "")
f.text(429, 80, "44개를 잃음", 14, "bad", True, "middle")
f.done()
