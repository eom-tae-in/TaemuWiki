"""30-39 장애 WebSocket 연결 끊김. 시각은 _examples/30-39에서 2026-12-25에 크롬 161로 잰 것이에요(소리는 10초마다, 서버는 30초 조용하면 끊음)."""
from netfig import Net

f = Net("30-39", "대표", "뒤로 보낸 탭이 소리를 낸 때", 236, "5분이 지나자 크롬이 타이머를 1분에 한 번만 깨워서, 다음 소리 전에 서버가 30초 조용하다며 끊었어요")
x = lambda t: 40 + (t - 230) * 4.6
f.line(x(230), 150, x(372), 150, "rest", width=2)
for t in (232, 242, 252, 262, 272, 282, 292, 313): f.shapes.append(f'<rect x="{x(t) - 4:g}" y="112" width="8" height="38" rx="3" fill="#2f6fed"/>')
f.shapes.append(f'<rect x="{x(313) + 6:g}" y="118" width="{(344 - 313) * 4.6 - 10:g}" height="32" rx="5" fill="#fdeaea"/>'); f.text(x(328.5), 139, "30초 조용함", 15, "bad", True, "middle")
f.shapes.append(f'<rect x="{x(344) - 3:g}" y="100" width="6" height="62" rx="3" fill="#d93025"/>'); f.text(x(344) + 10, 116, "서버가 끊음", 15, "bad", True)
f.text(x(262), 94, "10초마다", 15, "main", True, "middle"); f.text(x(308), 94, "늦어짐", 15, "shared", True, "middle")
for t, words in ((232, "232초"), (292, "292초"), (344, "344초")): f.text(x(t), 184, words, 14, "rest", False, "middle")
f.done()

f = Net("30-39", "누가_깨나", "소리를 누가 내나요", 0, "화면의 코드는 타이머가 늦춰지면 함께 늦어져요. 서버의 핑에는 브라우저가 직접 답해서 400초 뒤에도 연결돼 있었어요")
f.grid(100, [("화면의 코드가 보냄", [("10초마다", "good"), ("1분에 한 번", "bad"), ("344초에 끊김", "bad")]), ("서버가 핑을 보냄", [("10초마다", "good"), ("10초마다", "good"), ("연결됨", "good")])],
       heads=["앞에 있을 때", "뒤로 간 지 5분 뒤", "400초 뒤"], x=190, w=490, h=48, size=16)
f.done()
