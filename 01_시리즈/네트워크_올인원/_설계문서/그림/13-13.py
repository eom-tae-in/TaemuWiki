"""13-13 HTTPS 적용. 값은 _examples/13-13 실습에서 2026-12-24에 본 것이에요(nginx 1.29.8, Spring Boot 4.2.1)."""
from netfig import Net

f = Net("13-13", "대표", "어디에 붙이느냐가 누가 돌보느냐예요", 0, "AWS 로드밸런서에 붙이면 ACM이 갱신과 교체를 하고, nginx에 붙이면 certbot이 갱신하고 다시 읽게 해요. Spring Boot에 붙이면 파일을 바꾸면 스스로 읽어요")
for x, t in ((130, "붙이는 곳"), (368, "인증서를 바꾸는 것"), (604, "다시 읽기")): f.text(x, 82, t, 14, "plain", True, "middle")
for y, a, b, c, tone in ((96, "AWS 로드밸런서", "ACM이 저절로", "저절로", "good"), (158, "nginx", "certbot", "reload를 걸어 둬야", "main"), (220, "Spring Boot", "누군가 파일을 바꿈", "저절로, 켜 두면", "shared")):
    f.box(24, y, 212, 50, a, tone=tone, size=16); f.arrow(240, y + 25, 268, y + 25, "", tone=tone); f.box(272, y, 192, 50, b, tone="plain", size=15); f.arrow(468, y + 25, 508, y + 25, "", tone=tone); f.box(512, y, 184, 50, c, tone="plain", size=15)
f.done()

f = Net("13-13", "점검_결과", "브라우저에서 열린다고 끝이 아니에요", 0, "흔한 첫 설정은 중간 인증서가 빠지고 TLS 1.0을 받고 http를 그대로 열어 둬요. 고친 설정은 모두 바로잡혀요")
f.text(301, 82, "흔한 첫 설정", 15, "bad", True, "middle"); f.text(577, 82, "고친 설정", 15, "good", True, "middle")
for i, (n, a, b) in enumerate((("사슬", "21 (unable to verify…)", "0 (ok)"), ("TLS 1.0", "받음", "거절"), ("TLS 1.3", "거절", "받음"), ("http로 부르면", "200", "301"), ("HSTS", "없음", "max-age=300"))):
    y = 94 + i * 50; f.text(24, y + 26, n, 15, "plain", True); f.box(170, y, 262, 40, a, tone="bad", size=15); f.box(446, y, 262 - 12, 40, b, tone="good", size=15)
f.done()

f = Net("13-13", "ACM", "이름표 하나를 남겨 두면 계속 갱신돼요", 0, "ACM에 인증서를 신청하고 받은 CNAME을 DNS에 넣으면 발급돼요. 로드밸런서에 붙인 채 CNAME을 지우지 않으면 저절로 갱신돼요")
for x, a, b, tone in ((24, "신청", "도메인 이름", "main"), (200, "CNAME 넣기", "지우지 않기", "shared"), (376, "발급", "198일짜리", "main"), (552, "ALB에 붙이기", "443 리스너", "good")):
    f.box(x, 76, 144, 62, a, sub=b, tone=tone, size=15)
    if x < 552: f.arrow(x + 146, 107, x + 174, 107, "", tone="rest")
f.line(624, 142, 624, 176, "good"); f.line(624, 176, 448, 176, "good"); f.arrow(448, 176, 448, 142, "", tone="good"); f.text(536, 198, "45일 전에 저절로", 14, "good", True, "middle")
f.done()

f = Net("13-13", "바꾼_뒤", "파일을 바꾸고 기다려 봤어요", 0, "인증서 파일을 새것으로 바꾸자 reload-on-update를 켠 Spring Boot는 약 10초 뒤 새 인증서를 내밀었고, nginx는 다시 읽게 할 때까지 옛것을 내밀었어요")
f.match(72, [("Spring Boot", "reload-on-update: [[true]]", "10초쯤 뒤 새것", "good"), ("nginx", "ssl_certificate /certs/api.chain;", "계속 옛것", "bad")], ("", "", ""), (130, 320, 160))
f.done()

f = Net("13-13", "합친_그림", "완성된 길", 0, "손님이 http로 와도 301로 https로 보내요. 앞에서는 TLS 1.2와 1.3만 받고 HTTP/2로 말하며, 뒤쪽 Spring Boot까지 다시 잠그고 손님의 주소와 https였음을 적어 줘요")
f.box(24, 108, 110, 64, "손님", tone="plain", size=16)
f.box(268, 72, 170, 48, "80번", sub="301로 https에 보냄", tone="shared", size=15); f.box(268, 146, 170, 76, "443번", sub="TLS 1.2, 1.3, HTTP/2", tone="main", size=16)
f.arrow(138, 124, 264, 98, "http", tone="shared"); f.arrow(138, 158, 264, 184, "", tone="good"); f.text(196, 194, "https", 14, "good", False, "middle")
f.box(566, 146, 130, 76, "Spring Boot", sub="8443번", tone="good", size=16); f.arrow(442, 184, 562, 184, "다시 잠금", tone="good")
f.text(502, 214, "X-Forwarded-*", 13, "plain", False, "middle")
f.done()
