"""13-08 SNI와 ALPN과 ECH. 값은 _examples/13-08 실습에서 2026-12-24에 본 것이에요(nginx 1.29.8, OpenSSL 3.5, Go 1.27)."""
from netfig import Net

f = Net("13-08", "대표", "첫 메시지에 부를 이름과 쓸 말을 적어요", 0,
        "ClientHello에 이름 api.example.com과 약속 목록 h2, http/1.1을 적으면, 서버가 그 이름의 인증서와 h2를 골라요")
f.panel(24, 66, 300, 142, "손님의 첫 메시지", tone="main")
f.box(40, 100, 268, 42, "api.example.com", tone="shared", size=16); f.box(40, 152, 268, 42, "h2, http/1.1", tone="good", size=16)
f.arrow(330, 121, 446, 121, "SNI", tone="shared"); f.arrow(330, 173, 446, 173, "ALPN", tone="good")
f.box(450, 100, 246, 42, "api의 인증서를 냄", tone="shared", size=15); f.box(450, 152, 246, 42, "HTTP/2로 시작", tone="good", size=15)
f.done()

f = Net("13-08", "이름마다_인증서", "같은 주소라도 이름에 따라 다른 인증서가 와요", 0,
        "172.28.69.20:443 하나에 이름만 바꿔 연결했어요. api와 shop은 자기 인증서를 받고, 이름이 없거나 모르는 이름이면 기본 서버의 인증서를 받아요")
f.match(72, [("api.example.com", "CN=api.example.com", "맞음", "good"), ("shop.example.com", "CN=shop.example.com", "맞음", "good"), ("blog.example.com", "[[기본 서버의 것]]", "거절", "bad"), ("이름 없음", "[[기본 서버의 것]]", "거절", "bad")],
        ("SNI", "받은 인증서", ""), (180, 330, 120))
f.done()

f = Net("13-08", "약속_고르기", "둘 다 아는 것 가운데 하나를 골라요", 0, "손님이 h2와 http/1.1을 알 때 서버가 둘 다 알면 h2, 서버가 http/1.1만 알면 http/1.1이 돼요. 겹치는 것이 없으면 알림 120으로 끊겨요")
f.match(72, [("h2, http/1.1", "h2, http/1.1", "h2", "good"), ("h2, http/1.1", "http/1.1", "http/1.1", "main"), ("spdy/3", "h2, http/1.1", "끊김\n알림 120", "bad")], ("손님의 목록", "서버의 목록", "결과"), (190, 300, 140))
f.done()

f = Net("13-08", "겉과_속", "겉봉투에는 남의 이름을 적어요", 0, "길에서는 겉 이름 cdn.example.com과 144바이트 암호문만 보여요. 진짜 이름 api.example.com은 암호문 안에 있어요")
f.panel(24, 66, 672, 124, "길에서 보이는 첫 메시지", tone="rest")
f.box(44, 104, 230, 62, "cdn.example.com", sub="겉 이름", tone="rest", size=16)
f.panel(296, 98, 380, 76, "", tone="good"); f.text(312, 140, "암호문 144바이트", 14, "good", True); f.box(450, 108, 212, 56, "api.example.com", sub="진짜 이름", tone="good", size=16)
f.done()

f = Net("13-08", "열쇠_얻기", "숨길 열쇠는 DNS에서 받아요", 0, "손님이 DNS의 HTTPS 레코드에서 서버의 공개 키를 받아 진짜 이름을 잠그고, 서버가 개인 키로 풀어요")
f.box(24, 72, 180, 60, "DNS", sub="HTTPS 레코드의 ech=", tone="plan", size=16); f.arrow(208, 102, 268, 102, "공개 키", tone="plan")
f.box(272, 72, 180, 60, "손님", sub="진짜 이름을 잠금", tone="main", size=16); f.arrow(456, 102, 512, 102, "", tone="good"); f.box(516, 72, 180, 60, "서버", sub="개인 키로 풂", tone="good", size=16)
f.done()

f = Net("13-08", "누가_이름을_아나", "이름이 새는 곳은 두 군데예요", 0, "그냥 https는 DNS 질문과 첫 메시지에서 이름이 보여요. DoH만 쓰면 첫 메시지에서, ECH와 DoH를 함께 쓰면 어느 쪽에서도 보이지 않아요. IP 주소는 늘 보여요")
for x, t in ((190, "DNS 질문"), (362, "첫 메시지"), (534, "IP 주소")): f.text(x + 80, 82, t, 14, "rest", True, "middle")
for i, (n, a, b) in enumerate((("https", 1, 1), ("https + DoH", 0, 1), ("https + DoH + ECH", 0, 0))):
    y = 94 + i * 52
    f.text(24, y + 26, n, 14, "plain", True)
    for x, v in ((190, a), (362, b), (534, 1)): f.box(x, y, 160, 42, "보임" if v else "숨김", tone="bad" if v else "good", size=15)
f.done()
