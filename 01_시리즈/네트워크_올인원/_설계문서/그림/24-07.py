"""24-07 openssl s_client. 값은 _examples/24-07에서 2026-12-24에 본 것이에요(OpenSSL 3.0.13)."""
from netfig import Net

f = Net("24-07", "대표", "세 서버가 모두 0 (ok)로 보여요", 0, "이름이 다른 인증서도, TLS가 없는 포트도 Verify return code는 0 (ok)이에요. 이름 확인을 켜고 종료 코드를 보면 맞는 서버만 0이에요")
f.grid(82, [("맞는 서버", [("0 (ok)", "good"), ("0", "good")]), ("다른 이름의 인증서", [("0 (ok)", "good"), ("1", "bad")]), ("TLS가 없는 포트", [("0 (ok)", "good"), ("1", "bad")])],
       ["그냥 봤을 때의 글", "이름까지 볼 때의 종료 코드"], 200, 496, h=42)
f.done()

f = Net("24-07", "이름_없이", "IP로 물으면 다른 인증서가 와요", 0, "이름을 안 적고 IP로 접속하면 기본 서버인 shop.example.com의 인증서가, -servername을 적으면 api.example.com의 인증서가 와요")
for i, (name, cert, tone) in enumerate([("안 적음", "shop.example.com", "bad"), ("api.example.com", "api.example.com", "good")]):
    y = 92 + i * 60; f.box(24, y, 190, 42, name, tone=tone, size=15); f.arrow(214, y + 21, 256, y + 21, tone=tone)
    f.box(256, y, 170, 42, "198.51.100.20", tone="rest", size=15); f.arrow(426, y + 21, 468, y + 21, tone=tone); f.box(468, y, 228, 42, cert, tone=tone, size=15)
for x, t in [(119, "적어 보낸 이름"), (341, "접속한 주소"), (582, "받은 인증서")]: f.text(x, 80, t, 14, "rest", True, "middle")
f.done()

f = Net("24-07", "남은_날", "14일 안에 끝나는지 물었을 때", 0, "90일 남은 인증서는 0, 10일 남은 것과 이미 끝난 것은 1을 돌려줘요")
f.bars(76, [("90일 남음", 90, "종료 코드 0", "good"), ("10일 남음", 10, "종료 코드 1", "bad"), ("이미 끝남", 0, "종료 코드 1", "bad")], 90, 120, 420)
f.done()
