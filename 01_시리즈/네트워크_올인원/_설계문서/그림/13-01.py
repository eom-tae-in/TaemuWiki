"""13-01 HTTP의 보안 한계와 TLS의 목표. 값은 _examples/13-01 실습망에서 2026-12-24에 본 것이에요(curl 8.5, nginx 1.29.8)."""
from netfig import Net

# 대표
f = Net("13-01", "대표", "길 가운데에 누가 있을 때", 0,
        "http면 비밀번호가 보이고 값이 9000으로 바뀌고 가짜 서버가 답해요. https면 암호문만 보이고, 고치면 끊기고, 가짜는 인증서에서 걸려요")
f.text(292, 76, "http", 16, "bad", True, "middle"); f.text(570, 76, "https", 16, "good", True, "middle")
for i, (name, bad, good) in enumerate((("엿보기", "password=practice-1234", "eb ed 37 a5 1f 82 3c 43"), ("고치기", "2000원이 9000원으로", "연결이 끊김"), ("속이기", "가짜 서버가 답함", "인증서에서 걸림"))):
    y = 90 + i * 58
    f.text(24, y + 29, name, 16, "plain", True)
    f.box(160, y, 264, 46, bad, tone="bad", size=15); f.box(438, y, 258, 46, good, tone="good", size=15)
f.done()

# 3 연표
f = Net("13-01", "연표", "이름은 SSL에서 TLS로", 0, "SSL 2.0은 1995년, SSL 3.0은 1996년, TLS 1.0은 1999년, 1.1은 2006년, 1.2는 2008년, 1.3은 2018년이에요. 지금 쓰는 것은 1.2와 1.3이에요")
X = lambda year: 40 + (year - 1994) * 25
f.line(24, 142, 696, 142, "rest", width=3)
for year, name, ok, up in ((1995, "SSL 2.0", 0, True), (1996.9, "SSL 3.0", 0, False), (1999, "TLS 1.0", 0, True), (2006.3, "TLS 1.1", 0, True), (2008.6, "TLS 1.2", 1, False), (2018.6, "TLS 1.3", 1, True)):
    x, tone = X(year), "good" if ok else "bad"
    f.line(x, 142, x, 120 if up else 164, tone, width=3)
    f.box(min(614, max(24, x - 41)), 66 if up else 164, 82, 54, name, sub=str(int(year)), tone=tone, size=15)
f.text(690, 192, "초록만 지금 써요", 14, "good", True, "end")
f.done()

# 4.1 엿보기
f = Net("13-01", "엿보기", "같은 로그인 요청을 길 가운데에서 보면", 0,
        "http는 id=kim&password=practice-1234가 그대로 보이고, https는 17 03 03 00 c7 다음에 뜻 모를 199바이트가 보여요")
f.match(72, [("http", "POST /login HTTP/1.1\n…\n[[id=kim&password=practice-1234]]", "모두 읽음", "bad"),
             ("https", "[[17 03 03 00 c7]]\neb ed 37 a5 1f 82 3c 43 …", "종류와 길이만\n199바이트", "good")], ("", "길 가운데에서 본 것", "알 수 있는 것"), (90, 390, 132))
f.done()

# 4.2 고치기
f = Net("13-01", "고치기", "서버가 보낸 답을 길에서 고치면", 0,
        "http는 price=2000이 price=9000이 되어 도착하고 손님은 몰라요. https는 비트 하나만 바꿔도 bad record mac으로 끊겨요")
for y, name, sent, got, tone in ((78, "http", "price=2000", "price=9000", "bad"), (168, "https", "fb 3a 4a 9b …", "bad record mac", "good")):
    f.text(24, y + 34, name, 16, tone, True)
    f.box(96, y, 150, 58, sent, sub="서버가 보냄", tone="plain", size=15)
    f.box(320, y, 110, 58, "고침", sub="길 가운데", tone="shared", size=15)
    f.box(504, y, 192, 58, got, sub="손님이 받음" if tone == "bad" else "손님이 끊음", tone=tone, size=15)
    f.arrow(248, y + 29, 318, y + 29, "", tone="rest"); f.arrow(432, y + 29, 502, y + 29, "", tone="rest")
f.done()

# 4.3 속이기
f = Net("13-01", "속이기", "api.example.com이라고 우기는 서버", 0,
        "진짜는 믿는 기관이 서명한 인증서를, 가짜는 스스로 서명한 인증서를 내서 curl이 오류 60으로 거절해요")
f.match(72, [("진짜 서버", "이름   api.example.com\n서명   [[Practice Inter]]", "price=2000", "good"),
             ("가짜 서버", "이름   api.example.com\n서명   [[api.example.com]] (자기 자신)", "curl: (60)\nself-signed", "bad")], ("", "내민 인증서", "curl의 답"), (110, 346, 150))
f.done()

# 5.1 끼어든 층
f = Net("13-01", "끼어든_층", "HTTP와 TCP 사이에 층 하나가 끼어요", 0,
        "http는 HTTP 아래가 바로 TCP이고, https는 HTTP와 TCP 사이에 TLS가 있어요. HTTP와 TCP는 그대로예요")
for x, name, rows in ((60, "http, 80번", (("HTTP", "main"), None, ("TCP", "rest"), ("IP", "rest"))), (390, "https, 443번", (("HTTP", "main"), ("TLS", "good"), ("TCP", "rest"), ("IP", "rest")))):
    f.text(x + 135, 78, name, 15, "plain", True, "middle")
    for i, row in enumerate(rows):
        if row: f.box(x, 90 + i * 46, 270, 40, row[0], tone=row[1], size=16)
        else: f.arrow(x + 135, 132, x + 135, 178, "", tone="rest")
f.done()

# 5.2 레코드
f = Net("13-01", "레코드", "83바이트 요청이 105바이트가 됐어요", 0,
        "앞에 종류 1, 버전 2, 길이 2바이트가 붙고, 요청 83바이트와 진짜 종류 1바이트가 암호문이 되고, 끝에 확인용 꼬리 16바이트가 붙어요")
f.box(24, 74, 44, 60, "17", sub="종류", tone="shared", size=15); f.box(70, 74, 66, 60, "03 03", sub="버전", tone="shared", size=15); f.box(138, 74, 66, 60, "00 64", sub="길이", tone="shared", size=15)
f.box(206, 74, 370, 60, "암호문 84바이트", sub="요청 83 + 진짜 종류 1", tone="good", size=16); f.box(578, 74, 118, 60, "꼬리 16", sub="고쳤는지 확인", tone="plan", size=15)
f.text(114, 160, "5바이트, 보여요", 14, "shared", True, "middle"); f.text(451, 160, "100바이트, 뜻을 몰라요", 14, "good", True, "middle")
f.done()

# 6.1 두 단계
f = Net("13-01", "두_단계", "먼저 약속하고, 그다음에 보내요", 0,
        "새 연결에서 핸드셰이크에 2573바이트, 요청과 답에 301바이트를 썼어요. http는 257바이트였어요")
f.bars(66, [("http", 257, "요청과 답 257바이트", "main"), ("https, 요청과 답", 301, "301바이트", "good"), ("https, 처음의 약속", 2573, "2,573바이트", "shared")], 2573, x=170, w=400)
f.done()

# 7 합친 그림
f = Net("13-01", "합친_그림", "목표마다 맡은 도구가 달라요", 0,
        "엿보기는 기밀성, 대칭키 암호가 막고, 고치기는 무결성, 인증 태그가 막고, 속이기는 인증, 인증서와 서명이 막아요")
for x, t in ((94, "공격"), (314, "지키는 성질"), (567, "맡은 도구")): f.text(x, 74, t, 14, "rest", False, "middle")
for i, (a, g, t, tone) in enumerate((("엿보기", "기밀성", "대칭키 암호", "good"), ("고치기", "무결성", "인증 태그", "plan"), ("속이기", "인증", "인증서와 서명", "shared"))):
    y = 86 + i * 58
    f.box(24, y, 140, 46, a, tone="bad", size=16); f.box(234, y, 160, 46, g, tone=tone, size=16); f.box(464, y, 206, 46, t, tone=tone, size=16)
    f.arrow(166, y + 23, 232, y + 23, "", tone="rest"); f.arrow(396, y + 23, 462, y + 23, "", tone="rest")
f.done()
