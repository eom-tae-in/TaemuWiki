"""30-08 장애 Connection Reset. 값은 _examples/30-01에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("30-08", "대표", "쉬던 연결을 서로 다른 때에 놓았어요", 0, "서버는 오래 쉰 연결을 이미 닫았는데, 앱은 그 소식을 받기 전에 새 요청을 보내서 리셋을 받아요")
a, b = 130, 590
for x, t in ((a, "앱"), (b, "결제사")): f.box(x - 66, 66, 132, 38, t, tone="plain", size=16); f.line(x, 104, x, 312, "rest", width=2)
f.arrow(a, 130, b - 4, 130, ""); f.text(360, 122, "요청, 200", 14, "good", True, "middle")
f.text(360, 168, "쉬는 연결", 15, "plain", True, "middle")
f.box(b - 80, 178, 160, 32, "먼저 닫음", tone="shared", size=15)
f.arrow(a, 238, b - 4, 238, ""); f.text(360, 230, "다음 요청", 14, "main", True, "middle")
f.arrow(b, 290, a + 4, 290, ""); f.text(360, 282, "RST", 15, "bad", True, "middle")
f.done()

f = Net("30-08", "다시", "같은 리셋을 HttpClient가 받으면", 0, "GET은 새 연결로 조용히 다시 보내서 성공하고, POST는 예외로 알려 줘요")
for k, (m, how, end, tone) in enumerate((("GET", "새 연결로 다시 보냄", "200", "good"), ("POST", "다시 안 보냄", "예외", "bad"))):
    y = 80 + k * 54; f.box(24, y, 110, 40, m, tone="plain", size=17); f.arrow(140, y + 20, 196, y + 20, ""); f.box(202, y, 290, 40, how, tone="plain", size=16); f.arrow(498, y + 20, 554, y + 20, ""); f.box(560, y, 136, 40, end, tone=tone, size=17)
f.done()
