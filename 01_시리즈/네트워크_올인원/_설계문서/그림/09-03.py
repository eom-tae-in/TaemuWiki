"""09-03 3-Way Handshake. 시각은 _examples/09-01 실습망(왕복 100ms)의 캡처와 아무도 없는 주소로 연결한 기록이에요."""
from netfig import Net

f = Net("09-03", "대표", "번호를 알리고, 받았다는 답을 들어요", 0, "클라이언트가 번호 x를 알리면 서버가 x를 받았다는 답과 번호 y를 함께 보내고, 클라이언트가 y를 받았다고 답해요")
f.lanes("클라이언트", "서버", 62, 322, 1.25)
f.send(0, 50, "SYN: 제 번호는 x", "main"); f.send(55, 50, "SYN+ACK: x 받음, 제 번호는 y", "shared", back=True); f.send(110, 50, "ACK: y 받음", "main")
f.mark(105, "연결됨", "left", "good", True); f.mark(160, "연결됨", "right", "good", True)
f.done()

f = Net("09-03", "옛SYN", "뒤늦게 도착한 옛 SYN", 0, "옛 SYN의 번호 90이 도착하면 서버가 답하지만, 클라이언트는 보낸 적 없는 번호라 RST로 거절하고 서버가 지워요")
f.lanes("클라이언트", "서버", 62, 322, 1.25)
f.send(0, 50, "옛 SYN, 번호 90", "rest", dashed=True); f.send(55, 50, "90 받음, 제 번호는 y", "shared", back=True); f.send(110, 50, "RST: 거절", "bad")
f.mark(105, "모르는 번호", "left", "bad", True); f.mark(160, "지움", "right", "bad", True)
f.done()

f = Net("09-03", "비용", "첫 응답까지, 왕복 200ms일 때", 0, "새 연결은 TCP 200ms, TLS 1.3 200ms, 요청 200ms로 600ms이고, 재사용한 연결은 요청 200ms뿐이에요")
f.spans(66, [("새 연결", [(0, 200, "TCP", "shared"), (200, 400, "TLS 1.3", "plan"), (400, 600, "요청", "main")]), ("재사용", [(0, 200, "요청", "main")])], 600, x=110, w=586, h=44, ticks=(0, 200, 400, 600))
f.done()

f = Net("09-03", "구조", "서버 커널이 연결을 두는 두 곳", 0, "SYN이 오면 요청 소켓에 SYN_RECV로 있다가, ACK가 오면 Accept Queue에 ESTABLISHED로 옮겨지고, 프로그램이 accept로 꺼내요")
f.panel(110, 66, 440, 130, "커널", "rest")
f.box(128, 108, 180, 68, "요청 소켓", "SYN_RECV", tone="shared", size=17); f.box(362, 108, 172, 68, "Accept Queue", "ESTABLISHED", tone="good", size=17)
f.arrow(24, 142, 126, 142, "SYN", tone="main"); f.arrow(310, 142, 360, 142, "ACK", tone="main"); f.arrow(536, 142, 624, 142, "accept", tone="plan")
f.box(626, 108, 70, 68, "프로그램", tone="plan", size=15)
f.done()

f = Net("09-03", "재전송", "답이 없을 때 SYN을 다시 보내는 간격", 0, "처음 다섯 번은 1초 간격이고 2, 4, 8, 16, 32초로 늘어난 뒤 65초를 더 기다리고 133초에 포기해요")
f.spans(66, [("기다림", [(0, 5.1, "", "wait"), (5.1, 7.1, "", "wait"), (7.1, 11.2, "", "wait"), (11.2, 19.4, "8", "wait"), (19.4, 35.5, "16", "wait"), (35.5, 67.8, "32", "wait"), (67.8, 133.3, "65", "wait")])], 133.3, x=96, w=600, h=46, ticks=(0, 19.4, 35.5, 67.8, 133.3), unit="초에 포기")
f.done()

f = Net("09-03", "유실", "사라진 것과 다시 보내는 쪽", 0, "SYN을 잃으면 클라이언트가 1초 뒤, SYN+ACK를 잃으면 양쪽이, ACK를 잃으면 데이터가 대신하거나 서버가 1초 뒤 다시 보내요")
f.grid(66, rows=[("SYN", [("클라이언트가 SYN", "main"), ("1초", "bad")]), ("SYN+ACK", [("양쪽 모두", "shared"), ("1초", "bad")]), ("ACK, 조용함", [("서버가 SYN+ACK", "shared"), ("1초", "bad")]), ("ACK, 데이터 있음", [("데이터가 대신함", "good"), ("0초", "good")])], heads=["다시 보내는 것", "늦어짐"], x=200, w=496, h=40, size=16)
f.done()
