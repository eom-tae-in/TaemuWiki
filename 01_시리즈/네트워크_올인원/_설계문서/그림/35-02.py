"""35-02 계층과 프로토콜과 장비 정리표"""
from netfig import Net

f = Net("35-02", "대표", "무엇을 보고 무엇을 바꾸나요", 0, "스위치는 MAC을 보고 아무것도 안 바꿔요. 라우터는 IP를 보고 MAC과 TTL을 바꿔요. NAT 공유기는 주소와 포트를, L7 로드밸런서는 연결째 새로 만들어요")
f.grid(78, [
    ("스위치", [("MAC", "main"), ("없음", "rest")]),
    ("라우터", [("목적지 IP", "main"), ("MAC, TTL", "shared")]),
    ("방화벽", [("IP, 포트, 연결", "main"), ("없음", "rest")]),
    ("NAT", [("IP, 포트, 연결", "main"), ("주소와 포트", "shared")]),
    ("L7 로드밸런서", [("HTTP", "main"), ("연결을 새로 맺음", "bad")]),
], ["보는 것", "바꾸는 것"], 150, 546, 42, 16)
f.done()

f = Net("35-02", "이름표", "안에 든 것을 번호로 알려요", 0, "Ethernet의 0x0800은 안에 IPv4가, IP의 6은 안에 TCP가, 포트 443은 HTTPS 프로그램에게 간다는 뜻이에요")
x = 24
for i, (name, tag, nxt, tone) in enumerate((("Ethernet", "0x0800", "IPv4", "main"), ("IP", "6", "TCP", "shared"), ("TCP", "443", "HTTPS 서버", "plan"))):
    f.panel(x, 72, 200, 112, name, tone); f.box(x + 24, 112, 152, 50, tag, tone=tone, size=20)
    f.text(x + 100, 212, "안에 " + nxt if i < 2 else nxt + "에게", 15, "plain", True, "middle")
    if i < 2: f.arrow(x + 203, 137, x + 232, 137, "", tone=tone)
    x += 236
f.done()

f = Net("35-02", "다섯_자리", "요청 하나를 다섯 자리에서 잡았어요", 0, "MAC은 자리마다 바뀌고, 보낸 IP는 공유기와 로드밸런서에서만 바뀌고, 내용은 로드밸런서 뒤에서만 읽혀요")
f.grid(78, [
    ("노트북", [("192.168.0.10", "main"), ("64", "main"), ("TLS", "rest")]),
    ("공유기", [("203.0.113.10", "shared"), ("63", "main"), ("TLS", "rest")]),
    ("사업자", [("203.0.113.10", "shared"), ("62", "main"), ("TLS", "rest")]),
    ("클라우드", [("203.0.113.10", "shared"), ("61", "main"), ("TLS", "rest")]),
    ("로드밸런서", [("10.0.0.50", "bad"), ("64", "bad"), ("GET /bikes/123", "good")]),
], ["보낸 IP", "TTL", "담긴 것"], 130, 566, 38, 16)
f.done()

f = Net("35-02", "층층이", "무엇이 무엇 위에서 도나요", 0, "Ethernet과 Wi-Fi 위에 ARP와 IP가, IP 위에 ICMP, OSPF, TCP, UDP가, TCP 위에 BGP와 TLS가, UDP 위에 DNS와 QUIC이, TLS 위에 HTTP/2가, QUIC 위에 HTTP/3가 있어요")
f.box(24, 314, 672, 38, "Ethernet, Wi-Fi", tone="rest", size=16)
f.box(24, 266, 92, 38, "ARP", tone="main", size=16); f.box(126, 266, 570, 38, "IP", tone="main", size=16)
for x, w, t, tone in ((126, 78, "ICMP", "main"), (212, 78, "OSPF", "main"), (298, 194, "TCP", "shared"), (500, 196, "UDP", "shared")): f.box(x, 218, w, 38, t, tone=tone, size=16)
for x, w, t, tone in ((298, 72, "BGP", "main"), (378, 114, "TLS", "plan"), (500, 72, "DNS", "good"), (580, 116, "QUIC", "plan")): f.box(x, 170, w, 38, t, tone=tone, size=16)
f.box(378, 122, 114, 38, "HTTP/2", tone="good", size=16); f.box(580, 122, 116, 38, "HTTP/3", tone="good", size=16); f.box(378, 74, 114, 38, "gRPC", tone="good", size=16)
f.done()

f = Net("35-02", "겹", "단위는 안에 든 것째로 부르는 이름", 0, "프레임 안에 패킷이, 패킷 안에 세그먼트가, 세그먼트 안에 메시지가 들어 있어요. 저마다 MAC, IP, 포트, 이름이라는 주소를 써요")
f.panel(24, 66, 672, 190, "프레임", "rest"); f.text(676, 92, "MAC", 16, "rest", True, "end")
f.panel(56, 104, 608, 140, "패킷", "main"); f.text(644, 130, "IP", 16, "main", True, "end")
f.panel(88, 142, 544, 90, "세그먼트", "shared"); f.text(612, 168, "포트", 16, "shared", True, "end")
f.box(220, 176, 292, 42, "메시지  api.example.com", tone="good", size=16)
f.done()

f = Net("35-02", "공유기", "집의 공유기 한 대에 든 것", 0, "무선 AP와 스위치는 데이터 링크, 라우터와 NAT와 방화벽은 네트워크와 전송, DHCP와 DNS 전달은 응용의 일이에요")
for r, (name, tone, items) in enumerate((("응용", "good", ["DHCP 서버", "DNS 전달", "설정 화면"]), ("네트워크, 전송", "shared", ["라우터", "NAT", "방화벽"]), ("데이터 링크", "main", ["무선 AP", "스위치"]))):
    y = 70 + r * 58; f.text(24, y + 28, name, 15, tone, True); n = len(items); w = (536 - 12 * (n - 1)) / n
    for i, t in enumerate(items): f.box(160 + i * (w + 12), y, w, 44, t, tone=tone, size=16)
f.done()
