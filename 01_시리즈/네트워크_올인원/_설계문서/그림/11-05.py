"""11-05 DNS 레코드. 레코드의 값은 _examples/11-02의 실습망, 고른 횟수는 _examples/11-05/Services.java의 결과예요."""
from netfig import Net

# 대표
f = Net("11-05", "대표", "같은 이름도 종류를 바꿔 물으면 답이 달라요", 0,
        "example.com에 A를 물으면 IP, MX를 물으면 메일 서버, TXT를 물으면 글, CAA를 물으면 인증서를 발급해도 되는 기관이 나와요")
f.match(70, [("웹 접속", "example.com [[A]]", "198.51.100.10", "main"),
             ("메일 보내기", "example.com [[MX]]", "10 mail\n20 mail-backup", "shared"),
             ("위조 메일 막기", "example.com [[TXT]]", "v=spf1 mx -all", "plan"),
             ("인증서 발급", "example.com [[CAA]]", "letsencrypt.org", "good")], heads=("하려는 일", "질문", "답"))
f.done()

# 4.1 한 줄
f = Net("11-05", "한줄", "레코드 한 줄은 다섯 칸이에요", 0,
        "api.example.com은 이름, 300은 TTL, IN은 인터넷, A는 종류, 198.51.100.20은 값이에요")
x = 24
for value, w, name, tone in (("api.example.com.", 190, "이름", "main"), ("300", 70, "TTL(초)", "rest"), ("IN", 60, "인터넷", "rest"), ("A", 60, "종류", "shared"), ("198.51.100.20", 268, "값", "good")):
    f.box(x, 60, w, 48, value, tone=tone, size=16)
    f.text(x + w / 2, 132, name, 14, tone, True, "middle")
    x += w + 6
f.done()

# 4.3 별명
f = Net("11-05", "별명", "별명은 이름 전체를 다른 이름에 넘겨요", 0,
        "www.example.com은 CNAME으로 example.com을 가리키고, A도 MX도 example.com의 것이 나와요")
f.box(24, 84, 190, 58, "www.example.com", sub="CNAME만", tone="plan")
f.arrow(218, 113, 296, 113, tone="plan")
f.box(300, 84, 160, 58, "example.com", tone="main")
f.arrow(464, 104, 520, 78, tone="rest")
f.arrow(464, 122, 520, 150, tone="rest")
f.box(524, 58, 172, 44, "A 198.51.100.10", tone="good", size=14)
f.box(524, 128, 172, 44, "MX 10 mail", tone="good", size=14)
f.done()

# 4.4 메일
f = Net("11-05", "메일", "MX는 숫자가 작은 서버부터 시도해요", 0,
        "보내는 메일 서버는 숫자가 10인 mail에 먼저 보내고, 안 되면 20인 mail-backup에 보내요")
f.box(24, 92, 170, 54, "보내는 메일 서버", tone="rest")
f.arrow(198, 108, 396, 84, "먼저", tone="good")
f.arrow(198, 132, 396, 160, "안 되면", tone="shared")
f.box(400, 58, 296, 48, "10  mail.example.com", tone="good", size=15)
f.box(400, 136, 296, 48, "20  mail-backup.example.com", tone="shared", size=15)
f.done()

# 5.1 SRV
f = Net("11-05", "SRV", "SRV는 포트와 나눠 받을 비율까지 알려 줘요", 0,
        "_db._tcp.example.com의 SRV 레코드 두 개는 우선순위 10, 비율 60과 40, 포트 5432이고 1,000번 고르면 594번과 406번이에요")
x = 24
for value, w, name, tone in (("10", 90, "우선순위", "rest"), ("60", 90, "비율", "shared"), ("5432", 110, "포트", "main"), ("db1.example.com.", 364, "서버 이름", "good")):
    f.box(x, 60, w, 44, value, tone=tone, size=16)
    f.text(x + w / 2, 126, name, 14, tone, True, "middle")
    x += w + 6
f.bars(150, [("db1 (비율 60)", 594, "594번", "shared"), ("db2 (비율 40)", 406, "406번", "rest")], 1000)
f.done()

# 5.2 거꾸로
f = Net("11-05", "거꾸로", "IP로 이름을 찾을 때는 숫자를 뒤집어 이름으로 만들어요", 0,
        "198.51.100.20을 뒤집어 20.100.51.198.in-addr.arpa라는 이름으로 만들고 PTR을 물으면 api.example.com이 나와요")
f.box(24, 62, 150, 50, "198.51.100.20", tone="main", size=15)
f.arrow(178, 87, 214, 87, tone="rest")
f.box(218, 62, 270, 50, "20.100.51.198.in-addr.arpa", tone="plan", size=15)
f.arrow(492, 87, 540, 87, "PTR", tone="good")
f.box(544, 62, 152, 50, "api.example.com", tone="good", size=15)
f.done()

# 6.1 HTTPS 레코드
f = Net("11-05", "HTTPS", "HTTPS 레코드가 있으면 첫 접속부터 HTTP/3이에요", 0,
        "레코드가 없으면 TCP 1왕복, TLS 1왕복 뒤 HTTP/2로 요청하고, 있으면 QUIC 1왕복 뒤 HTTP/3으로 요청해요")
f.spans(62, [("없을 때", [(0, 1, "TCP", "rest"), (1, 2, "TLS", "rest"), (2, 3, "HTTP/2 요청", "main")]),
             ("있을 때", [(0, 1, "QUIC", "rest"), (1, 2, "HTTP/3 요청", "good")])], 3, x=110, w=586, h=40, ticks=(0, 1, 2, 3), unit="왕복")
f.done()
