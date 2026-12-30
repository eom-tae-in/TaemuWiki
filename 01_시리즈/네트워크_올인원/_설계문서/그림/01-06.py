"""01-06 통신 방향과 전달 대상. 실습 결과는 _examples/01-06에서 2026-12-23에 본 것이에요."""
from netfig import Net

def cast(f, x, y, w, title, tone, names, hit, src="보냄"):
    f.panel(x, y, w, 172, title, tone); cx = x + w / 2; f.box(cx - 32, y + 34, 64, 34, src, tone=tone, size=13)
    k = len(names); step = w / k
    for i, a in enumerate(names):
        c = x + step * (i + .5); on = i in hit; f.box(c - step / 2 + 5, y + 122, step - 10, 36, a, tone=tone if on else "rest", size=13)
        if on: f.arrow(cx, y + 70, c, y + 120, tone=tone)

f = Net("01-06", "대표", "한 번 보내면 누가 받나요", 0, "유니캐스트는 한 대, 브로드캐스트는 모두, 멀티캐스트는 가입한 쪽만 받아요")
cast(f, 24, 66, 212, "유니캐스트", "main", ("A", "B", "C"), (0,)); cast(f, 254, 66, 212, "브로드캐스트", "bad", ("A", "B", "C"), (0, 1, 2)); cast(f, 484, 66, 212, "멀티캐스트", "good", ("가입", "가입", "C"), (0, 1))
f.done()

f = Net("01-06", "방향", "언제 말할 수 있나요", 0, "단방향은 한쪽만, 반이중은 번갈아, 전이중은 동시에 말해요")
f.spans(76, [("단방향: 왼쪽", [(0, 10, "말함", "main")]), ("오른쪽", []), ("반이중: 왼쪽", [(0, 3, "말함", "main"), (6.4, 10, "말함", "main")]), ("오른쪽", [(3.2, 6.2, "말함", "shared")]), ("전이중: 왼쪽", [(0, 10, "말함", "main")]), ("오른쪽", [(0, 10, "말함", "shared")])], end=10, x=150, w=536, h=26, gap=9, ticks=(), unit="")
f.done()

f = Net("01-06", "층마다", "같은 통신도 층마다 답이 달라요", 0, "WebSocket과 TCP는 전이중이고 그 아래 Wi-Fi는 반이중이에요")
for i, (a, b, tone) in enumerate((("WebSocket", "동시에", "good"), ("TCP", "동시에", "good"), ("Wi-Fi", "번갈아", "shared"))): f.box(120, 68 + i * 56, 260, 46, a, tone="plain", size=16); f.box(400, 68 + i * 56, 200, 46, b, tone=tone, size=16)
f.done()

f = Net("01-06", "애니캐스트", "같은 주소가 세 도시에 있어요", 0, "서울, 도쿄, 런던이 모두 203.0.113.53이고 라우팅이 가까운 서울을 골라요")
f.box(24, 122, 130, 56, "손님", tone="main", size=16); f.box(270, 122, 130, 56, "라우팅", tone="plan", size=16)
for i, (a, t) in enumerate((("서울", "good"), ("도쿄", "rest"), ("런던", "rest"))): f.box(530, 66 + i * 62, 166, 50, a, "203.0.113.53", tone=t, size=15)
f.arrow(156, 150, 268, 150, tone="main"); f.arrow(402, 140, 528, 94, tone="good"); f.line(402, 150, 528, 153, "rest"); f.line(402, 160, 528, 215, "rest")
f.done()

f = Net("01-06", "버리는_곳", "가입하지 않으면 어디서 버리나요", 0, "스위치, 카드, 커널 순서로 거르고 앱까지는 가지 않아요")
for i, (a, b, t) in enumerate((("스위치", "안 보냄", "shared"), ("카드", "버림", "shared"), ("커널", "버림", "shared"), ("앱", "아무것도 모름", "good"))):
    f.box(24 + i * 176, 82, 144, 66, a, b, tone=t, size=17)
    if i: f.arrow(170 + (i - 1) * 176, 115, 198 + (i - 1) * 176, 115, tone="rest")
f.done()

f = Net("01-06", "실습", "실제로 받은 곳", 0, "유니캐스트는 r2만, 브로드캐스트는 셋 다, 멀티캐스트는 가입한 r1과 r2만 받았어요")
f.grid(72, [("유니캐스트", [("", "rest"), ("받음", "main"), ("", "rest")]), ("브로드캐스트", [("받음", "bad"), ("받음", "bad"), ("받음", "bad")]), ("멀티캐스트", [("받음", "good"), ("받음", "good"), ("", "rest")])], heads=("r1 (가입)", "r2 (가입)", "r3"), x=150, w=546, h=40, size=15)
f.done()
