"""12-01 HTTP의 등장 배경과 특징. 답은 모두 _examples/12-01의 앱 두 대에서 받은 값이에요."""
from netfig import Net

# 대표
f = Net("12-01", "대표", "서버는 요청에 담긴 것만 보고 답해요", 0,
        "로그인한 app1은 카드를 주고, 카드를 담은 요청은 처음 보는 app2도 mina로 알아보지만, 카드가 없으면 모른다고 답해요")
f.match(70, [("로그인", "POST /login?mina", "app1\n카드를 줌", "main"),
             ("카드를 담아서", "GET /me\nCookie: [[card=mina.6787a6b5…]]", "app2\nmina", "good"),
             ("카드 없이", "GET /me", "app2\n모름", "bad")], heads=("보낸 때", "보낸 요청", "답한 서버"))
f.done()

# 4.3 연결은 사람이 아니다
f = Net("12-01", "섞인_연결", "두 손님이 뒤쪽 연결 하나를 함께 써요", 0,
        "mina와 다른 손님이 프록시에 따로 연결해도, 프록시와 app1 사이는 연결 하나라서 app1에는 같은 연결로 보여요")
f.box(24, 64, 150, 50, "mina", sub="로그인함", tone="main")
f.box(24, 150, 150, 50, "다른 손님", sub="로그인 안 함", tone="plan")
f.box(270, 100, 140, 64, "프록시", tone="rest")
f.box(546, 100, 150, 64, "app1", sub="연결 = mina?", tone="bad")
f.arrow(178, 89, 266, 120, tone="main")
f.arrow(178, 175, 266, 146, tone="plan")
f.arrow(414, 132, 542, 132, "연결 하나", tone="bad")
f.done()

# 4.4 연결
f = Net("12-01", "연결_수", "한 연결로 이어 보내면 왕복이 줄어요", 0,
        "요청 세 번에 HTTP/1.0은 연결도 세 번이라 여섯 왕복, HTTP/1.1은 연결 한 번이라 네 왕복이에요")
c = ("연결", "shared")
f.spans(62, [("HTTP/1.0", [(0, 1, *c), (1, 2, "요청 1", "main"), (2, 3, *c), (3, 4, "요청 2", "main"), (4, 5, *c), (5, 6, "요청 3", "main")]),
             ("HTTP/1.1", [(0, 1, *c), (1, 2, "요청 1", "main"), (2, 3, "요청 2", "main"), (3, 4, "요청 3", "main")])],
        6, x=120, w=576, ticks=(0, 2, 4, 6), unit="왕복")
f.done()

# 5.1 뜻과 옮기는 방법
f = Net("12-01", "층", "뜻은 하나, 옮기는 방법은 셋이에요", 0,
        "메서드, 상태 코드, 헤더의 뜻은 RFC 9110 하나에 있고, 그것을 HTTP/1.1은 글자로, HTTP/2와 HTTP/3는 프레임으로 옮겨요")
f.box(24, 60, 672, 56, "뜻: 메서드, 상태 코드, 헤더", sub="RFC 9110", tone="main", size=17)
for x, n, s, d, t in ((24, "HTTP/1.1", "글자 줄", "TCP", "rest"), (252, "HTTP/2", "프레임", "TCP", "plan"), (480, "HTTP/3", "프레임", "QUIC (UDP)", "good")):
    f.box(x, 126, 216, 54, n, sub=s, tone=t)
    f.box(x, 186, 216, 34, d, tone="plain", size=14)
f.done()

# 5.2 사이에 선 서버
f = Net("12-01", "사이", "요청 하나가 연결 네 개를 지나요", 0,
        "브라우저, CDN, 로드밸런서, Nginx, 앱 사이에 연결이 하나씩 따로 있어요")
names = (("브라우저", "main"), ("CDN", "shared"), ("로드밸런서", "shared"), ("Nginx", "shared"), ("앱", "good"))
for i, (n, t) in enumerate(names):
    f.box(24 + i * 141, 64, 108, 52, n, tone=t, size=15)
    if i:
        f.arrow(24 + i * 141 - 31, 90, 24 + i * 141 - 3, 90, tone="rest")
        f.text(24 + i * 141 - 17, 140, f"연결 {i}", 13, "rest", anchor="middle")
f.done()

# 6.1 껐다 켜면
f = Net("12-01", "재시작", "서버의 기억은 재시작하면 사라져요", 0,
        "app1을 껐다 켜면 메모리에 둔 세션은 모름이 되고, 요청에 담긴 카드는 그대로 mina로 읽혀요")
f.text(262, 70, "재시작 전", 14, "rest", True, "middle")
f.text(538, 70, "재시작 뒤", 14, "rest", True, "middle")
for y, n, a, b in ((82, "app1의 메모리", ("mina", "good"), ("모름", "bad")), (132, "요청의 카드", ("mina", "good"), ("mina", "good"))):
    f.text(24, y + 25, n, 14, "plain", True)
    f.box(150, y, 224, 40, a[0], tone=a[1])
    f.box(426, y, 224, 40, b[0], tone=b[1])
    f.arrow(378, y + 20, 422, y + 20, tone="rest")
f.done()
