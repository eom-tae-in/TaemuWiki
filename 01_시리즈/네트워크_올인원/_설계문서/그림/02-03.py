"""02-03 TCP/IP 모델과 실제 인터넷 구조."""
from netfig import Net

f = Net("02-03", "대표", "위도 아래도 많은데, 가운데는 IP 하나예요", 0, "위에는 HTTP, DNS, SSH, Redis, Kafka, 화상 통화가 있고 아래에는 Ethernet, Wi-Fi, LTE, 위성이 있어요")
for i, a in enumerate(("HTTP", "DNS", "SSH", "Redis", "Kafka", "화상 통화")): f.box(40 + i * 108, 66, 100, 42, a, tone="main", size=15)
for i, a in enumerate(("TCP", "UDP")): f.box(232 + i * 132, 122, 124, 42, a, tone="shared", size=16)
f.box(284, 178, 152, 46, "IP", tone="bad", size=20)
for i, a in enumerate(("Ethernet", "Wi-Fi", "LTE, 5G", "위성")): f.box(100 + i * 132, 238, 124, 42, a, tone="good", size=15)
f.done()

f = Net("02-03", "대응", "번호는 언제나 OSI의 것이에요", 0, "TCP/IP의 인터넷 계층은 아래에서 두 번째지만 L3라고 불러요")
H = 32; Y = 88
def col(x, w, head, rows):
    f.text(x + w / 2, 80, head, 14, "rest", True, "middle"); y = Y
    for a, n, t in rows: f.box(x, y, w, n * H + (n - 1) * 4, a, tone=t, size=15); y += n * (H + 4)
col(24, 200, "OSI", (("7 응용", 1, "main"), ("6 표현", 1, "main"), ("5 세션", 1, "main"), ("4 전송", 1, "shared"), ("3 네트워크", 1, "plan"), ("2 데이터 링크", 1, "good"), ("1 물리", 1, "good")))
col(260, 200, "교과서의 5계층", (("응용", 3, "main"), ("전송", 1, "shared"), ("네트워크", 1, "plan"), ("링크", 1, "good"), ("물리", 1, "good")))
col(496, 200, "TCP/IP (RFC 1122)", (("응용", 3, "main"), ("전송", 1, "shared"), ("인터넷 (L3)", 1, "plan"), ("링크", 2, "good")))
f.done()

f = Net("02-03", "허리", "실제로 통하는 조건이 올라왔어요", 0, "처음에는 IP만 맞으면 됐지만 지금은 TCP나 UDP의 443까지 맞아야 널리 통해요")
f.text(150, 84, "처음", 15, "rest", True, "middle"); f.box(60, 98, 180, 50, "IP", tone="good", size=18)
f.arrow(260, 123, 370, 123, "NAT, 방화벽", tone="bad")
f.text(530, 84, "지금", 15, "rest", True, "middle"); f.box(400, 98, 260, 50, "TCP 443, UDP 443", tone="shared", size=17); f.box(400, 154, 126, 44, "IPv4", tone="good", size=16); f.box(534, 154, 126, 44, "IPv6", tone="good", size=16)
f.done()

f = Net("02-03", "경계", "TLS는 프로세스에, TCP는 커널에 있어요", 0, "앱과 TLS 라이브러리는 프로세스마다 따로, 소켓과 TCP와 IP와 드라이버는 커널에 하나예요")
f.panel(24, 66, 672, 96, "사용자 공간: 프로세스마다 따로", "main"); f.panel(24, 196, 672, 96, "커널: 컴퓨터에 하나", "shared")
for x, a in ((44, "Spring"), (376, "curl")): f.box(x, 100, 140, 46, a, tone="main", size=16); f.box(x + 148, 100, 140, 46, "TLS", tone="good", size=16)
for i, a in enumerate(("소켓", "TCP, UDP", "IP", "드라이버")): f.box(44 + i * 160, 230, 148, 46, a, tone="shared", size=16)
f.arrow(114, 164, 114, 194, tone="rest"); f.text(130, 185, "시스템 콜", 14, "rest", True)
f.done()

f = Net("02-03", "번호표", "번호표를 세 번 보고 주인을 찾아요", 0, "EtherType으로 IP를, 프로토콜 번호로 TCP를, 포트로 앱을 찾아요")
f.match(76, [("프레임", "EtherType 0x0800", "IPv4", "good"), ("IP 헤더", "프로토콜 6", "TCP", "plan"), ("TCP 헤더", "목적지 포트 8080", "Tomcat", "shared")], heads=("보는 곳", "번호표", "넘겨받는 쪽"), widths=(150, 280, 190), mono=False)
f.done()

f = Net("02-03", "전체", "앱에서 앱까지, 층과 자리를 함께 봐요", 0, "HTTP와 TLS는 앱, TCP와 IP는 커널, 링크는 카드가 하고 라우터는 IP까지만 봐요")
for x, n in ((24, "노트북"), (516, "서버")):
    f.text(x + 90, 80, n, 14, "rest", True, "middle")
    for i, (a, b, t) in enumerate((("HTTP, TLS", "앱", "main"), ("TCP", "커널", "shared"), ("IP", "커널", "plan"), ("링크", "카드", "good"))): f.box(x, 90 + i * 52, 180, 44, a, b, tone=t, size=15)
f.text(360, 184, "라우터", 14, "rest", True, "middle"); f.box(280, 194, 160, 44, "IP", tone="plan", size=15); f.box(280, 246, 160, 44, "링크", tone="good", size=15)
f.arrow(206, 268, 278, 268, tone="main"); f.arrow(442, 268, 514, 268, tone="main")
f.done()
