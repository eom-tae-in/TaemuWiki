"""04-03 MAC 주소."""
from netfig import Net

f = Net("04-03", "대표", "서버가 보는 것은 바로 앞 라우터의 MAC", 0, "휴대전화의 MAC 주소는 공유기까지만 쓰이고, 라우터를 지날 때마다 보낸 곳의 MAC이 바뀌어요")
for x, n, t in ((24, "휴대전화", "main"), (214, "공유기", "plain"), (404, "라우터", "plain"), (594, "서버", "good")): f.box(x, 74, 102, 54, n, tone=t, size=17)
for x, s, t in ((126, "휴대전화", "main"), (316, "공유기", "shared"), (506, "라우터", "bad")): f.arrow(x + 2, 101, x + 86, 101, tone=t); f.text(x + 44, 152, "보낸 MAC", 13, "rest", anchor="middle"); f.text(x + 44, 172, s, 15, t, True, "middle")
f.done()

f = Net("04-03", "배정", "앞은 IEEE가, 나머지는 회사가", 0, "MA-L은 24비트씩, MA-M은 28과 20비트, MA-S는 36과 12비트예요")
for y, (n, a) in zip((76, 128, 180), (("MA-L", 24), ("MA-M", 28), ("MA-S", 36))):
    k = 560 / 48; f.text(24, y + 26, n, 16, "plain", True); f.box(130, y, a * k - 2, 40, f"IEEE {a}비트", tone="main", size=15); f.box(130 + a * k, y, (48 - a) * k, 40, f"회사 {48 - a}비트" if a < 36 else f"{48 - a}비트", tone="shared", size=15)
f.done()

f = Net("04-03", "글자", "두 번째 글자만 보면 알아요", 0, "2, 6, A, E는 직접 정한 한 장비의 주소, 0, 4, 8, C는 IEEE가 배정한 주소, 홀수 자리는 그룹 주소예요")
for i, c in enumerate("0123456789ABCDEF"):
    t = "rest" if int(c, 16) & 1 else "good" if int(c, 16) & 2 else "main"
    f.box(24 + i * 42.2, 78, 38, 46, c, tone=t, size=18)
for x, s, t in ((24, "0 4 8 C: 배정받은 주소", "main"), (250, "2 6 A E: 직접 정한 주소", "good"), (486, "홀수: 그룹 주소", "rest")): f.text(x, 154, s, 15, t, True)
f.done()

f = Net("04-03", "묶음", "IP는 한 줄, MAC은 세 줄", 0, "이웃한 세 대의 IP는 192.0.2.0/24 한 줄로 묶이지만 MAC은 서로 달라서 한 줄씩 적어야 해요")
f.panel(24, 66, 326, 178, "IP 주소", "good"); f.panel(370, 66, 326, 178, "MAC 주소", "bad")
for i, (a, b) in enumerate((("192.0.2.10", "00:1a:2b:…"), ("192.0.2.11", "da:a1:19:…"), ("192.0.2.12", "3c:22:fb:…"))):
    y = 98 + i * 46; f.box(40, y, 116, 36, a, tone="plain", size=14); f.arrow(158, y + 18, 196, 162, tone="good"); f.box(386, y, 116, 36, b, tone="plain", size=14); f.arrow(504, y + 18, 560, y + 18, tone="bad"); f.box(562, y, 118, 36, "따로 한 줄", tone="bad", size=14)
f.box(200, 138, 136, 48, "192.0.2.0/24", "한 줄", tone="good", size=15)
f.done()
