"""30-06 장애 Connection Timeout. 값은 _examples/30-01에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("30-06", "대표", "앱이 보는 글은 같고, 사라진 곳은 달라요", 0, "가는 길이 막히면 상대에 도착하지 않고, 오는 길이 막히면 상대는 답했고, 줄이 차면 도착했지만 답을 안 해요")
f.grid(100, [("가는 길이 막힘", [("보냄", "good"), ("안 옴", "bad"), ("안 함", "rest")]),
             ("오는 길이 막힘", [("보냄", "good"), ("왔음", "good"), ("SYN+ACK 보냄", "bad")]),
             ("앱의 줄이 참", [("보냄", "good"), ("왔음", "good"), ("안 함", "bad")])],
       heads=["앱의 SYN", "상대에 도착", "상대의 답"], x=170, w=510, h=40, size=15)
f.done()

T = [0, 1, 2, 3, 4, 5, 7, 11, 19, 35, 67]
f = Net("30-06", "침묵", "시간을 안 정하면 Linux가 SYN을 보내는 때", 0, "1초마다 다섯 번 더 보내고 그 뒤로 간격이 두 배씩 늘어, 131초가 지나야 포기해요")
x0, w = 40, 620
f.line(x0, 130, x0 + w, 130, "rest", width=3)
for t in T: f.line(x0 + w * t / 135, 106, x0 + w * t / 135, 130, "main", width=3)
x = x0 + w * 131 / 135; f.line(x, 96, x, 130, "bad", width=4); f.text(x, 86, "포기", 15, "bad", True, "middle")
for t in (0, 11, 19, 35, 67, 131): f.text(x0 + w * t / 135, 154, f"{t}초" if t in (0, 131) else str(t), 14, "plain", False, "middle")
f.done()
