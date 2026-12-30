"""02-02 OSI 7계층. 바이트는 _examples/02-02를 JDK 25로 실행한 것이에요."""
from netfig import Net

L = ("7 응용", "6 표현", "5 세션", "4 전송", "3 네트워크", "2 데이터 링크", "1 물리")
f = Net("02-02", "대표", "번호는 OSI, 실제는 네 덩어리예요", 0, "7, 6, 5는 앱이 한꺼번에 하고 4와 3은 커널, 2와 1은 네트워크 카드가 해요")
for i, a in enumerate(L): f.box(24, 66 + i * 34, 220, 29, a, tone=("main", "main", "main", "shared", "plan", "good", "good")[i], size=15)
f.box(300, 66, 300, 97, "앱 하나가 다 해요", "HTTP", tone="main", size=17); f.box(300, 168, 300, 29, "커널: TCP, UDP", tone="shared", size=15); f.box(300, 202, 300, 29, "커널: IP", tone="plan", size=15); f.box(300, 236, 300, 63, "네트워크 카드", "Ethernet, Wi-Fi", tone="good", size=17)
f.done()

f = Net("02-02", "장비", "어디까지 읽느냐가 장비의 이름이에요", 0, "스위치는 2계층, 라우터는 3계층, L4 로드밸런서는 4계층, L7 로드밸런서는 7계층까지 읽어요")
for i, (a, n, b, t) in enumerate((("스위치", 2, "MAC", "good"), ("라우터", 3, "IP", "plan"), ("L4 로드밸런서", 4, "포트", "shared"), ("L7 로드밸런서", 7, "경로, 쿠키", "main"))):
    x = 40 + i * 168; f.box(x, 262 - n * 26, 130, n * 26, str(n), b, tone=t, size=20); f.text(x + 65, 284, a, 15, t, True, "middle")
f.done()

f = Net("02-02", "끝까지", "컴퓨터까지, 그리고 프로그램까지", 0, "네트워크 계층은 컴퓨터까지 데려가고 전송 계층은 그 안의 프로그램까지 데려가요")
f.box(24, 122, 130, 56, "노트북", tone="main", size=16); f.panel(340, 66, 356, 176, "서버 198.51.100.20", "plan")
f.box(556, 98, 120, 46, "웹 서버", tone="shared", size=15); f.box(556, 176, 120, 46, "SSH", tone="rest", size=15)
f.arrow(156, 150, 338, 150, "3 네트워크: IP", tone="plan"); f.arrow(350, 150, 554, 121, "4 전송: 포트 443", tone="shared")
f.done()

f = Net("02-02", "글자", "같은 글자, 다른 바이트", 0, "강남역이 UTF-8로는 9바이트, EUC-KR로는 6바이트의 전혀 다른 값이 돼요")
f.match(76, [("UTF-8", "ea b0 95 eb 82 a8 ec 97 ad", "9바이트", "main"), ("EUC-KR", "b0 ad b3 b2 bf aa", "6바이트", "shared")], heads=("약속", "강남역", "크기"), widths=(130, 340, 150))
f.done()

f = Net("02-02", "단위", "위층의 전부가 아래층의 짐이에요", 0, "TCP 세그먼트는 TCP 헤더와 HTTP 데이터로 이루어지고 통째로 IP의 짐이 돼요")
f.box(24, 72, 120, 48, "TCP 헤더", tone="shared", size=15); f.box(148, 72, 548, 48, "HTTP 데이터", tone="main", size=16)
f.box(24, 158, 90, 48, "IP 헤더", tone="plan", size=15); f.box(118, 158, 578, 48, "TCP 세그먼트 전체", tone="shared", size=16)
f.arrow(400, 122, 400, 156, tone="rest")
f.done()

f = Net("02-02", "전체", "장비마다 올라가는 높이가 달라요", 0, "스위치는 데이터 링크까지, 라우터는 네트워크까지만 올라갔다가 다시 내려와요")
T = (("7, 6, 5 앱", "main"), ("4 전송", "shared"), ("3 네트워크", "plan"), ("2, 1 카드", "good"))
for x, n, top in ((24, "노트북", 0), (204, "스위치", 3), (384, "라우터", 2), (564, "서버", 0)):
    for i in range(top, 4): f.box(x, 66 + i * 48, 130, 40, T[i][0], tone=T[i][1], size=15)
    f.text(x + 65, 276, n, 15, "rest", True, "middle")
for x in (156, 336, 516): f.arrow(x, 230, x + 46, 230, tone="main")
f.done()
