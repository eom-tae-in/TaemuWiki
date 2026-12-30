"""01-03 클라이언트와 서버 그리고 P2P. 실습 결과는 _examples/01-03에서 2026-12-23에 본 것이에요."""
from netfig import Net

f = Net("01-03", "대표", "컴퓨터는 켜져 있어도 서버만 없을 수 있어요", 0, "한 컴퓨터에서 8080을 듣는 웹 서버는 연결을 받고, 9000은 듣는 프로그램이 없어 거절돼요")
f.box(24, 86, 130, 50, "손님", tone="main", size=16); f.box(24, 174, 130, 50, "손님", tone="main", size=16)
f.panel(300, 66, 396, 178, "켜져 있는 컴퓨터 한 대", "rest"); f.box(330, 100, 150, 50, "포트 8080", tone="good", size=16); f.box(520, 100, 150, 50, "웹 서버", tone="good", size=16); f.box(330, 178, 150, 50, "포트 9000", tone="bad", size=16); f.box(520, 178, 150, 50, "없음", tone="rest", size=16)
f.arrow(156, 111, 328, 125, "연결", tone="good"); f.arrow(156, 199, 328, 203, "거절", tone="bad"); f.arrow(482, 125, 518, 125, tone="good")
f.done()

f = Net("01-03", "한곳", "기록이 한곳에 있어야 한 명만 빌려요", 0, "각자 기록을 가지면 둘 다 빌리지만 기록이 서버 한곳에 있으면 먼저 온 mina만 빌려요")
f.grid(72, [("각자 기록", [("빌림", "bad"), ("빌림", "bad"), ("한 대를 둘이", "bad")]), ("서버에 기록", [("빌림", "good"), ("이미 나감", "shared"), ("한 명만", "good")])], heads=("mina", "jun", "결과"), x=120, w=576, h=46, size=16)
f.done()

f = Net("01-03", "역할", "가운데 있으면 둘 다 해요", 0, "브라우저가 부르면 대여 서비스는 서버이고, 대여 서비스가 결제와 Redis와 DB를 부르면 클라이언트예요")
f.box(24, 126, 140, 60, "브라우저", tone="main", size=16); f.box(270, 116, 170, 80, "대여 서비스", tone="shared", size=17)
for i, a in enumerate(("결제 서비스", "Redis", "MariaDB")): f.box(556, 68 + i * 64, 140, 50, a, tone="good", size=16); f.arrow(442, 156, 554, 93 + i * 64, tone="shared")
f.arrow(166, 156, 268, 156, tone="main"); f.text(270, 104, "여기서는 서버", 14, "main", True); f.text(270, 222, "여기서는 클라이언트", 14, "shared", True)
f.done()

f = Net("01-03", "세_구조", "누가 가지고 있나요", 0, "한곳에 모으기는 서버 하나가 주고, 나눠 맡기는 여러 서버가 하나처럼 주고, P2P는 받은 사람이 다시 줘요")
for x, t, tone in ((24, "한곳에 모으기", "main"), (258, "나눠 맡기", "shared"), (492, "P2P", "good")): f.panel(x, 66, 204, 176, t, tone)
f.box(86, 104, 80, 38, "서버", tone="main", size=14)
for i in range(3): f.box(36 + i * 62, 188, 54, 36, "손님", tone="rest", size=13); f.arrow(63 + i * 62, 186, 126, 144, tone="rest")
f.box(272, 104, 80, 38, "서버 1", tone="shared", size=14); f.box(368, 104, 80, 38, "서버 2", tone="shared", size=14)
for i in range(3): f.box(270 + i * 62, 188, 54, 36, "손님", tone="rest", size=13)
f.arrow(297, 186, 310, 144, tone="rest"); f.arrow(359, 186, 404, 144, tone="rest"); f.arrow(421, 186, 410, 144, tone="rest")
f.box(560, 104, 68, 36, "피어", tone="good", size=14); f.box(504, 188, 68, 36, "피어", tone="good", size=14); f.box(616, 188, 68, 36, "피어", tone="good", size=14)
f.line(580, 142, 544, 186, "good"); f.line(608, 142, 644, 186, "good"); f.line(574, 206, 614, 206, "good")
f.done()

f = Net("01-03", "대기열", "앱이 멈춰도 연결은 돼요", 0, "커널이 연결을 완성해 줄에 세우고 앱이 꺼내 가요. 앱이 멈추면 줄에서 기다려요")
f.box(24, 112, 120, 56, "손님", tone="main", size=16)
f.panel(236, 66, 236, 142, "커널", "shared"); 
for i in range(3): f.box(254 + i * 68, 112, 58, 56, "연결", tone="shared" if i else "main", size=14)
f.box(566, 112, 130, 56, "앱", "멈춤", tone="bad", size=16)
f.arrow(146, 140, 252, 140, "연결됨", tone="good"); f.arrow(474, 140, 564, 140, "", tone="bad"); f.text(518, 128, "안 꺼냄", 14, "bad", True, "middle")
f.done()

f = Net("01-03", "실습", "서버가 있을 때와 없을 때", 0, "켜진 서버에는 답이 오고, 같은 포트로 또 켜면 실패하고, 서버를 끄면 거절돼요")
f.match(76, [("말 걸기", "printf 'hello\\n' | nc -w 2 127.0.0.1 9000", "echo hello", "good"), ("하나 더 켜기", "java _examples/01-03/EchoServer.java 9000", "이미 쓰는 포트", "bad"), ("끈 뒤 말 걸기", "nc -v -w 2 127.0.0.1 9000 < /dev/null", "거절", "bad")], widths=(130, 360, 130))
f.done()
