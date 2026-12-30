"""14-13 프론트엔드와 백엔드 도메인이 다를 때. 값은 _examples/14-13 실습에서 2026-12-24에 잰 것이에요(Chrome 161, 왕복 50ms, 세 번 가운데 값)."""
from netfig import Net

Q, D, C, S, R, B = "rest", "plan", "main", "shared", "good", "bad"
f = Net("14-13", "대표", "멀리 둘수록 느리고, 로그인이 풀려요", 0, "화면은 www.example.com이에요. API를 같은 주소의 /api에 두면 첫 수정이 56ms, 서브도메인이면 111ms, 다른 사이트면 112ms이고 사파리처럼 제3자 쿠키를 막는 브라우저에서 로그인이 풀려요")
f.grid(84, [("www.example.com/api", (("59ms", R), ("56ms", R), ("이어짐", R))), ("api.example.com", (("218ms", S), ("111ms", S), ("이어짐", R))), ("www.example.net", (("218ms", S), ("112ms", S), ("풀림", B)))],
       ("첫 조회", "첫 수정", "제3자 쿠키를 막으면"), 216, 480)
f.done()

f = Net("14-13", "세_배치", "브라우저가 보는 주소가 달라요", 0, "프록시로 모으면 브라우저는 주소 하나만 알아요. 서브도메인과 다른 사이트는 브라우저가 API를 직접 불러요")
for y, name, tone, mid in ((74, "프록시", R, None), (168, "서브도메인", S, "api.example.com"), (262, "다른 사이트", B, "www.example.net")):
    f.text(24, y + 32, name, 15, tone, True); f.box(130, y, 110, 56, "브라우저", tone="now", size=15)
    if mid is None:
        f.arrow(244, y + 28, 316, y + 28, "", tone=R); f.box(320, y, 190, 56, "www.example.com", sub="/api/ 는 넘겨요", tone=R, size=15); f.arrow(514, y + 28, 582, y + 28, "", tone=Q); f.box(586, y, 110, 56, "API", tone="plain", size=15)
    else:
        f.arrow(244, y + 28, 502, y + 28, "직접", tone=tone); f.box(506, y, 190, 56, mid, sub="API", tone=tone, size=15)
f.done()

f = Net("14-13", "시간", "더 드는 것은 연결과 묻기예요", 0, "서브도메인의 첫 조회는 DNS와 연결 때문에 218ms가 걸리고, 첫 수정은 먼저 묻는 요청 때문에 두 번 오가요")
y = f.spans(96, [("프록시", [(0, 59, "조회", R)]), ("서브도메인", [(0, 53, "DNS", D), (53, 163, "연결", C), (163, 218, "조회", R)])], 218, x=130, w=566, ticks=())
f.text(24, 84, "첫 조회", 15, "plain", True); f.text(24, y + 24, "첫 수정", 15, "plain", True)
f.spans(y + 36, [("프록시", [(0, 56, "수정", R)]), ("서브도메인", [(0, 55, "묻기", S), (55, 111, "수정", R)])], 218, x=130, w=566, ticks=(0, 56, 111, 218))
f.done()

f = Net("14-13", "개발_주소", "localhost와 127.0.0.1은 다른 사이트예요", 0, "화면이 localhost:3000일 때예요. API를 localhost:8080으로 부르면 쿠키가 다시 오고 127.0.0.1:8080으로 부르면 SameSite=Lax 쿠키가 안 와요")
f.grid(84, [("localhost:8080", (("다시 옴", R), ("다시 옴", R))), ("127.0.0.1:8080", (("안 옴", B), ("다시 옴", R)))], ("SameSite=Lax", "SameSite=None"), 216, 480)
f.done()
