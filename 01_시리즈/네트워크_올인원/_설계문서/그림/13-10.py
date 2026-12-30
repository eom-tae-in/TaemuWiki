"""13-10 mTLS. 값은 _examples/13-10 실습에서 2026-12-24에 본 것이에요(nginx 1.29.8, curl 8.18, JDK 25.0.5)."""
from netfig import Net

f = Net("13-10", "대표", "서버도 손님의 신분증을 봐요", 0, "보통 TLS에서는 서버만 인증서를 내밀어요. mTLS에서는 주문 서비스도 결제 서비스에 자기 인증서를 내밀어요")
for y, name, both in ((70, "보통 TLS", False), (156, "mTLS", True)):
    f.text(24, y + 34, name, 15, "main" if both else "rest", True)
    f.box(130, y, 190, 58, "주문 서비스", sub="order-service" if both else "누구인지 모름", tone="good" if both else "rest", size=16)
    f.box(506, y, 190, 58, "결제 서비스", sub="api.example.com", tone="good", size=16)
    f.arrow(502, y + 18 if both else y + 30, 324, y + 18 if both else y + 30, "인증서", tone="good")
    if both: f.arrow(324, y + 46, 502, y + 46, "", tone="good"); f.text(413, y + 66, "인증서", 14, "good", False, "middle")
f.done()

f = Net("13-10", "더해지는_메시지", "메시지 셋이 더해져요", 0, "서버가 첫 답에 손님의 인증서를 달라고 하고, 손님은 마지막 메시지에 인증서와 서명을 붙여요. 왕복은 늘지 않아요")
f.lanes("손님", "서버", 66, 312, 2.0)
f.send(6, 25, "첫 메시지", "rest"); f.send(36, 25, "인증서 + [당신 것도 주세요]", "main", back=True)
f.send(68, 25, "[내 인증서 + 서명] + 요청", "good")
f.done()

f = Net("13-10", "nginx의_대답", "어떤 인증서를 내밀었나", 0, "맞는 인증서만 통과하고, 없거나 틀리면 400이에요. 까닭은 nginx의 info 기록에 남아요")
f.match(72, [("order-service", "안녕하세요, [[CN=order-service]]", "통과", "good"), ("안 냄", "client sent [[no required]] SSL certificate", "400", "bad"), ("스스로 서명", "(18:[[self-signed certificate]])", "400", "bad"),
             ("서버용 인증서", "(26:[[unsuitable certificate purpose]])", "400", "bad"), ("기한 지남", "(10:[[certificate has expired]])", "400", "bad")], ("내민 인증서", "nginx의 말", ""), (140, 370, 90))
f.done()

f = Net("13-10", "신분과_권한", "누구인지와 해도 되는지는 달라요", 0, "review-service의 인증서도 진짜지만 결제는 order-service만 부를 수 있어서 403이에요")
f.match(72, [("order-service", "GET /pay", "200", "good"), ("review-service", "GET /pay", "403", "bad")], ("진짜 인증서", "", ""), (170, 330, 110))
f.done()

f = Net("13-10", "머리말_위조", "덮어쓰지 않으면 남이 적은 이름이 와요", 0, "인증서 없는 손님이 X-Client-Name을 적어 보냈어요. nginx가 덮어쓰면 비고, 덮어쓰지 않으면 뒤의 서버가 order-service로 믿어요")
f.box(24, 78, 190, 150, "", tone="bad"); f.text(119, 116, "인증서 없는 손님", 15, "bad", True, "middle"); f.text(119, 158, "X-Client-Name:", 13, "plain", False, "middle"); f.text(119, 180, "CN=order-service", 13, "plain", True, "middle")
for y, what, got, tone in ((78, "덮어씀", "null", "good"), (166, "덮어쓰지 않음", "CN=order-service", "bad")):
    f.arrow(218, y + 31, 286, y + 31, "", tone="rest"); f.box(290, y, 150, 62, "nginx", sub=what, tone=tone, size=16); f.arrow(444, y + 31, 502, y + 31, "", tone=tone); f.box(506, y, 190, 62, got, sub="뒤의 서버가 읽은 이름", tone=tone, size=15)
f.done()

f = Net("13-10", "합친_그림", "세 가지를 차례로 물어요", 0, "서버가 진짜인지는 손님이, 손님이 진짜인지는 서버가 서로 다른 기관으로 확인해요. 그 뒤에 이 일을 해도 되는지를 따로 물어요")
for x, q, who, ca, tone in ((24, "진짜 서버인가", "손님이 확인", "Practice Root", "main"), (256, "진짜 손님인가", "서버가 확인", "Service CA", "shared"), (488, "해도 되는 일인가", "서버가 확인", "이름마다 정한 규칙", "good")):
    f.box(x, 72, 208, 64, q, sub=who, tone=tone, size=17); f.text(x + 104, 168, ca, 14, tone, True, "middle")
    if x < 480: f.arrow(x + 210, 104, x + 230, 104, "", tone="rest")
f.text(128, 192, "실패: 손님이 끊음", 14, "plain", False, "middle"); f.text(360, 192, "실패: 400이나 알림", 14, "plain", False, "middle"); f.text(592, 192, "실패: 403", 14, "plain", False, "middle")
f.done()
