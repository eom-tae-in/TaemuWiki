"""02-07 계층별 장애. 시간은 _examples/02-07에서 고장을 내고 잰 것이에요."""
from netfig import Net

f = Net("02-07", "대표", "얼마나 기다렸는지가 단서예요", 0, "포트가 닫혔으면 2ms, 경로가 없으면 3ms, 다음 홉이 답이 없으면 3초, 조용히 사라지면 타임아웃까지 기다려요")
f.bars(66, [("포트가 닫힘", 30, "2ms  refused", "good"), ("경로가 없음", 30, "3ms  unreachable", "good"), ("다음 홉이 없음", 3062, "3.1초  No route", "shared"), ("조용히 사라짐", 5008, "5초  timed out", "bad")], 5008, x=170, w=370)
f.done()

f = Net("02-07", "세_모습", "누가 말해 줬나요?", 0, "내 커널이 알거나, 서버나 라우터가 알려 주거나, 아무도 말해 주지 않아요")
for i, (a, b, t) in enumerate((("내 커널이 알아요", "즉시", "good"), ("상대가 알려 줘요", "왕복 한 번", "shared"), ("아무도 말이 없어요", "타임아웃까지", "bad"))):
    y = 70 + i * 66; f.box(24, y, 170, 50, a, b, tone=t, size=15); f.box(230, y + 5, 90, 40, "나", tone="plain", size=15); f.box(606, y + 5, 90, 40, "서버", tone="plain", size=15)
    if i == 0: f.line(322, y + 25, 350, y + 25, t); f.text(362, y + 31, "×", 20, t, True)
    if i == 1: f.arrow(324, y + 16, 602, y + 16, tone=t); f.arrow(602, y + 36, 324, y + 36, tone=t)
    if i == 2: f.line(324, y + 25, 460, y + 25, t); f.text(470, y + 31, "×", 20, t, True)
f.done()

f = Net("02-07", "세_질문", "번호 대신 세 가지를 물어요", 0, "ARP는 Ethernet 위에서 주소를 찾고, ICMP는 IP 위에서 IP의 오류를 알리고, TLS와 QUIC은 앱 안에서 돌아요")
f.grid(82, [("ARP", [("Ethernet", "good"), ("IP로 MAC 찾기", "plain"), ("커널", "shared")]), ("ICMP", [("IP", "plan"), ("IP의 오류 알리기", "plain"), ("커널", "shared")]), ("TLS", [("TCP", "shared"), ("신원 확인, 암호화", "plain"), ("앱", "main")]), ("QUIC", [("UDP", "shared"), ("전송 계층의 일", "plain"), ("앱", "main")])], ["무엇 위에", "무엇을 위해", "어디에서"], 100, 596, 42)
f.done()

f = Net("02-07", "가운데", "TCP 연결 한 번이 네 층을 정리해요", 0, "nc가 성공하면 물리부터 전송까지 정상이고 남은 것은 TLS와 HTTP예요")
for i, (a, t) in enumerate((("HTTP", "rest"), ("TLS", "rest"), ("4 전송", "good"), ("3 네트워크", "good"), ("2 데이터 링크", "good"), ("1 물리", "good"))): f.box(60, 66 + i * 38, 220, 32, a, tone=t, size=15)
f.text(316, 106, "아직 몰라요", 16, "rest", True); f.box(316, 142, 330, 146, "nc -vz 성공", "한 번에 모두 정상", tone="good", size=20)
f.done()

f = Net("02-07", "굳음", "읽을 수 있으면 굳어져요", 0, "중간 장비는 TCP 헤더를 읽고 모르는 모양을 버려요. QUIC은 암호화해서 못 읽게 해요")
for y, a, b, t, m in ((70, "TCP의 새 옵션", "읽고, 모르면 버려요", "bad", "×"), (140, "QUIC의 새 기능", "못 읽고 지나가게 해요", "good", "")):
    f.box(24, y, 170, 50, a, tone="main", size=15); f.box(270, y, 210, 50, "중간 장비", b, tone=t, size=15); f.box(576, y, 120, 50, "서버", tone="plain", size=16); f.arrow(196, y + 25, 268, y + 25, tone="main")
    if m: f.line(482, y + 25, 520, y + 25, t); f.text(526, y + 32, m, 20, t, True)
    else: f.arrow(482, y + 25, 574, y + 25, tone=t)
f.done()
