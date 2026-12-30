"""17-02 Socket API. 값은 _examples/17-02 실습에서 2026-12-24에 본 것이에요(Linux 6.18)."""
from netfig import Net

f = Net("17-02", "대표", "accept를 부르기 전에 이미 연결됐어요", 0, "서버가 listen까지 하면 커널이 혼자 악수를 끝내요. 손님의 connect가 성공하고 데이터도 보낸 뒤에야 서버가 accept를 불렀어요")
f.lanes("손님", "서버", 66, 456, 2.0, xl=210, xr=510)
f.mark(6, "listen()", "right", "shared", True); f.mark(18, "connect()", "left", "main", True)
f.send(18, 14, "SYN", "main"); f.send(34, 14, "SYN-ACK, 커널이 보냄", "shared", back=True); f.send(50, 14, "ACK", "main")
f.mark(56, "연결 성공", "left", "good", True)
f.mark(80, "write(\"hi\")", "left", "main", True); f.send(80, 14, "hi", "main"); f.mark(112, "accept() = 5", "right", "good", True); f.mark(128, "read() = 2", "right", "good", True)
f.mark(146, "close()", "left", "main", True); f.send(146, 14, "FIN", "main"); f.mark(170, "read() = 0", "right", "rest", True)
f.done()

f = Net("17-02", "두_소켓", "문은 하나, 손님은 여럿", 300, "앱의 번호 5는 듣는 소켓이고 6, 7, 8은 손님마다 하나씩인 연결된 소켓이에요. 네 소켓 모두 서버 포트는 8080이에요")
f.text(44, 74, "앱의 번호", 14, "rest"); f.text(200, 74, "커널의 소켓", 14, "rest")
for i, (n, a, b, t) in enumerate([("5", "LISTEN", "8080 ← 누구든", "shared"), ("6", "ESTAB", "8080 ↔ 44410", "main"), ("7", "ESTAB", "8080 ↔ 44440", "main"), ("8", "ESTAB", "8080 ↔ 44426", "main")]):
    y = 88 + i * 50
    f.box(44, y, 70, 38, n, tone=t, size=16); f.arrow(118, y + 19, 194, y + 19, "", tone=t); f.box(200, y, 110, 38, a, tone=t, size=15); f.box(322, y, 200, 38, b, tone=t, size=15); f.text(540, y + 24, "새 손님의 줄" if i == 0 else "버퍼 두 개", 14, t)
f.done()

f = Net("17-02", "오류", "함수마다 주는 오류가 달라요", 0, "듣는 곳이 없으면 connect가, 쓰는 포트면 bind가, 끊긴 상대면 write나 read가 오류를 줘요")
f.match(72, [("듣는 곳이 없음", "connect() = -1 [[Connection refused]]", "RST를 받음", "bad"), ("쓰는 포트", "bind() = -1 [[Address already in use]]", "패킷 없음", "shared"),
             ("닫은 상대", "write() = 2\nwrite() = -1 [[Broken pipe]]", "두 번째에야", "bad"), ("안 읽고 닫은 상대", "read() = -1 [[Connection reset by peer]]", "RST를 받음", "bad"), ("번호가 모자람", "socket() = -1 [[Too many open files]]", "패킷 없음", "shared")], ("상황", "함수와 오류", "까닭"), (150, 380, 110))
f.done()
