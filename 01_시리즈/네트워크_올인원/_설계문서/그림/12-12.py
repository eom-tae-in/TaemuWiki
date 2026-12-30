"""12-12 HTTP/3와 QPACK. 바이트와 시간은 12-12 실습에서 nginx 1.29.8과 주고받은 것이에요."""
from netfig import Net

f = Net("12-12", "대표", "조각 하나가 없어졌을 때", 0,
        "HTTP/2는 한 줄이라 뒤의 조각이 모두 기다리고, HTTP/3는 요청마다 줄이 달라 그 줄만 기다려요")
f.panel(24, 60, 672, 84, "HTTP/2 (TCP 한 줄)")
for i, (t, c) in enumerate((("사진 1", "good"), ("", ""), ("사진 2", "wait"), ("사진 3", "wait"), ("사진 2", "wait"))):
    x = 40 + i * 129
    if t == "": f.empty(x, 94, 120, 36); f.text(x + 60, 117, "없어짐", 14, "bad", True, "middle")
    elif c == "wait": f.box(x, 94, 120, 36, t + " 멈춤", tone="shared", size=14)
    else: f.box(x, 94, 120, 36, t, tone=c, size=14)
f.panel(24, 154, 672, 168, "HTTP/3 (요청마다 한 줄)")
for r, name in enumerate(("사진 1", "사진 2", "사진 3")):
    y = 188 + r * 43
    for i in range(3 if r else 2):
        x = 40 + i * 129
        if r == 0 and i == 1: f.empty(x, y, 120, 36); f.text(x + 60, y + 23, "없어짐", 14, "bad", True, "middle")
        else: f.box(x, y, 120, 36, name, tone="good", size=14)
    f.text(560, y + 24, "이 줄만 멈춤" if r == 0 else "올라감", 14, "bad" if r == 0 else "good", True, "middle")
f.done()

f = Net("12-12", "조각의_크기", "hi를 담은 DATA 조각 (바이트)", 0,
        "HTTP/2는 9바이트 머리에 본문 3바이트, HTTP/3는 종류와 길이 2바이트에 본문 3바이트예요")
f.text(24, 80, "HTTP/2  12바이트", 14, "shared", True)
f.fields(90, [[("길이", 3, "3", "main"), ("종류", 1, "0", "plan"), ("깃발", 1, "1", "plan"), ("스트림 번호", 4, "1", "shared"), ("본문", 3, "hi", "good")]], bits=12, ruler=False)
f.text(24, 166, "HTTP/3  5바이트", 14, "good", True)
f.fields(176, [[("종류", 1, "0", "plan"), ("길이", 1, "3", "main"), ("본문", 3, "hi", "good")]], w=280, bits=5, ruler=False)
f.done()

f = Net("12-12", "연결_안의_줄", "연결 하나에 이런 줄이 있어요", 0,
        "제어 스트림, 표에 적을 내용을 보내는 스트림, 표를 받았다고 알리는 스트림이 하나씩 있고, 요청은 0, 4, 8번 스트림에 하나씩 실려요")
for i, (n, s, t) in enumerate((("제어", "SETTINGS", "rest"), ("표에 적기", "QPACK", "plan"), ("표를 받음", "QPACK", "plan"), ("스트림 0", "GET /hi  →  200, hi", "good"), ("스트림 4", "GET /cookie  →  200", "good"))):
    y = 62 + i * 46
    f.box(24, y, 150, 38, n, tone=t, size=14); f.line(174, y + 19, 696, y + 19, t, width=2)
    w = 260 if i > 2 else 120
    f.shapes.append(f'<rect x="{435 - w / 2:g}" y="{y + 6:g}" width="{w}" height="26" fill="#FBFAF7"/>'); f.text(435, y + 24, s, 14, t if t != "rest" else "plain", False, "middle")
f.done()

f = Net("12-12", "번호로_쓰기", "헤더를 이렇게 바꿔 보내요", 0,
        "메서드와 스킴은 번호 하나로, 경로는 이름만 번호로 쓰고 값은 글자로, 전에 적어 둔 쿠키는 새 표의 번호로 보내요")
f.match(70, [("통째로 번호", ":method: GET", "d1\n늘 있는 17번", "good"), ("이름만 번호", ":path: /hi", "51 03 2f 68 69\n1번 이름 + 값", "shared"),
             ("새 표의 번호", "cookie: color=blue", "80\n적어 둔 첫 줄", "plan")], heads=("", "보내려는 헤더", "실제로 가는 바이트"))
f.done()

f = Net("12-12", "표를_기다려요", "쿠키의 내용이 1초 늦게 오면", 0,
        "번호를 쓰지 않은 요청은 바로 답이 오고, 쿠키를 번호로만 쓴 요청은 쿠키의 내용이 도착한 1초에야 답이 와요")
f.spans(70, [("쿠키 없는 요청", [(0, 0.12, "", "good")]), ("번호로만 쓴 요청", [(0, 1.0, "내용을 기다림", "wait"), (1.0, 1.12, "", "good")]),
             ("쿠키의 내용", [(1.0, 1.12, "", "plan")])], 1.2, ticks=(0, 1.0), unit="초")
f.done()

f = Net("12-12", "옮겨_가기", "처음은 TCP, 다음은 UDP", 366,
        "처음에는 TCP로 HTTP/2를 쓰고, 답에 적힌 Alt-Svc를 보고 다음부터 UDP로 HTTP/3를 써요")
f.lanes("브라우저", "서버 443번", 62, 350, 1, tones=("main", "good"))
f.send(14, 26, "TCP  GET / (HTTP/2)", tone="shared", where=0.45); f.send(64, 26, "200  Alt-Svc: h3=\":443\"", tone="shared", back=True, where=0.55)
f.mark(118, "외워 둠", "left", "main", True); f.send(144, 26, "UDP  GET /bikes (HTTP/3)", tone="good", where=0.45); f.send(194, 26, "200", tone="good", back=True)
f.done()

f = Net("12-12", "층으로_견주기", "무엇이 어디로 옮겨 갔나", 0,
        "1.1과 2는 TLS와 TCP 위에 있고, 3은 스트림과 암호를 품은 QUIC과 UDP 위에 있어요. 맨 위의 뜻은 셋이 같아요")
f.box(24, 62, 672, 40, "메서드, 상태 코드, 헤더의 뜻", tone="main", size=15)
cols = (("HTTP/1.1", (("글자", 92, "rest"), ("TLS", 42, "plan"), ("TCP", 42, "shared"))), ("HTTP/2", (("프레임, HPACK", 42, "rest"), ("스트림", 42, "good"), ("TLS", 42, "plan"), ("TCP", 42, "shared"))),
        ("HTTP/3", (("프레임, QPACK", 42, "rest"), ("QUIC: 스트림 + TLS", 92, "good"), ("UDP", 42, "shared"))))
for i, (n, parts) in enumerate(cols):
    x = 24 + i * 228; y = 112
    for t, h, c in parts: f.box(x, y, 216, h, t, tone=c, size=14); y += h + 8
    f.text(x + 108, 330, n, 15, "plain", True, "middle")
f.done()
