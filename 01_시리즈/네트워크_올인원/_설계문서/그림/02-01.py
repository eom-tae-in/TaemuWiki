"""02-01 계층화가 필요한 이유. 결과는 _examples/02-01을 실행한 것이에요."""
from netfig import Net

f = Net("02-01", "대표", "아래를 갈아 끼워도 위는 그대로예요", 0, "HTTP와 TCP와 IP는 그대로 두고 맨 아래만 Wi-Fi에서 유선으로 바꿔요")
for x, a, t in ((60, "Wi-Fi", "shared"), (420, "유선", "good")):
    for i, b in enumerate(("HTTP", "TCP", "IP")): f.box(x, 66 + i * 46, 240, 38, b, tone="plain", size=16)
    f.box(x, 66 + 3 * 46, 240, 42, a, tone=t, size=17)
f.arrow(306, 225, 414, 225, "바꿈", tone="good")
f.done()

f = Net("02-01", "조합", "공통 층 하나가 12를 7로 줄여요", 0, "앱 셋과 연결 방법 넷을 직접 이으면 선이 12개, 가운데 공통 층을 두면 7개예요")
f.panel(24, 66, 326, 200, "직접 이으면 12개", "bad"); f.panel(370, 66, 326, 200, "공통 층이 있으면 7개", "good")
A = ("웹", "메일", "파일"); L = ("선", "Wi-Fi", "LTE", "위성")
for base, col in ((24, "bad"), (370, "good")):
    ax = [base + 60 + i * 103 for i in range(3)]; lx = [base + 43 + i * 80 for i in range(4)]
    if base == 24:
        for a in ax:
            for l in lx: f.line(a, 138, l, 218, col)
    else:
        for a in ax: f.line(a, 138, a, 160, col)
        for l in lx: f.line(l, 194, l, 218, col)
        f.box(base + 24, 160, 278, 34, "공통 층", tone="good", size=15)
    for a, n in zip(ax, A): f.box(a - 38, 102, 76, 36, n, tone="main", size=14)
    for l, n in zip(lx, L): f.box(l - 34, 218, 68, 36, n, tone="shared", size=14)
f.done()

f = Net("02-01", "네_말", "위아래는 부탁, 옆은 약속이에요", 0, "HTTP는 TCP에게 소켓으로 부탁하고, TCP는 상대의 TCP와 약속을 지켜요")
for x, n in ((90, "내 컴퓨터"), (450, "서버")):
    f.text(x + 90, 82, n, 14, "rest", True, "middle"); f.box(x, 94, 180, 46, "HTTP", tone="main", size=17); f.box(x, 190, 180, 46, "TCP", tone="shared", size=17); f.arrow(x + 90, 142, x + 90, 188, tone="main")
f.text(192, 171, "부탁 (인터페이스)", 14, "main", True); f.arrow(272, 213, 448, 213, "약속 (프로토콜)", tone="shared"); f.line(272, 117, 448, 117, "rest"); f.text(360, 108, "약속", 14, "rest", True, "middle")
f.done()

f = Net("02-01", "메우기", "아래의 부족함을 위에서 메워요", 0, "IP는 사라질 수 있고 TCP가 메우고, TCP는 누구나 볼 수 있고 TLS가 메워요")
for i, (a, b, t) in enumerate((("TLS", "남이 못 봐요", "good"), ("TCP", "빠짐없이 와요. 하지만 남이 봐요", "shared"), ("IP", "주소로 가요. 하지만 사라져요", "bad"))): f.box(60, 68 + i * 58, 130, 48, a, tone=t, size=18); f.text(214, 98 + i * 58, b, 16, t, True)
f.done()

f = Net("02-01", "실습", "HTTP 코드는 한 글자도 안 바꿨어요", 0, "TCP와 IPv4, Unix 소켓 위에서 같은 답이 나와요")
f.match(76, [("TCP/IPv4", "/127.0.0.1:39243", "200 OK", "good"), ("Unix 소켓", "/tmp/net16555804885534761756/bike.sock", "200 OK", "good")], heads=("아래층", "주소", "HTTP의 결과"), widths=(130, 350, 140))
f.done()

f = Net("02-01", "전체", "내려가고, 건너가고, 올라가요", 0, "내 컴퓨터의 HTTP에서 Wi-Fi까지 내려가 서버의 Ethernet에서 HTTP까지 올라가요. 같은 층끼리는 약속으로 이어져요")
for x, n, last in ((90, "내 컴퓨터", "Wi-Fi"), (450, "서버", "Ethernet")):
    f.text(x + 90, 80, n, 14, "rest", True, "middle")
    for i, (a, t) in enumerate((("HTTP", "main"), ("TCP", "shared"), ("IP", "plan"), (last, "good"))): f.box(x, 90 + i * 46, 180, 38, a, tone=t, size=16)
for i in range(3): f.line(276, 109 + i * 46, 444, 109 + i * 46, "rest")
f.text(360, 101, "같은 층의 약속", 13, "rest", True, "middle")
f.arrow(60, 96, 60, 262, tone="main"); f.arrow(660, 262, 660, 96, tone="main"); f.arrow(274, 247, 446, 247, "실제로 가는 길", tone="main")
f.done()
