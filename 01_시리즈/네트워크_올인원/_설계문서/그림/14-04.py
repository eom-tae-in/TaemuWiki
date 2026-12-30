"""14-04 쿠키와 브라우저 저장소. 값은 _examples/14-04 실습에서 2026-12-24에 본 것이에요(Chrome 161, nginx 1.29.8)."""
from netfig import Net

def grid(f, y, rows, heads, x, w, h=42):
    n = len(heads); cw = (w - 10 * (n - 1)) / n
    for i, head in enumerate(heads): f.text(x + i * (cw + 10) + cw / 2, y, head, 14, "plain", True, "middle")
    for r, (name, cells) in enumerate(rows):
        yy = y + 14 + r * (h + 10); f.text(24, yy + h / 2 + 5, name, 15, "plain", True)
        for i, (text, tone) in enumerate(cells): f.box(x + i * (cw + 10), yy, cw, h, text, tone=tone, size=15)

G, N = ("감", "good"), ("안 감", "rest")
f = Net("14-04", "대표", "쿠키가 따라가는지는 누가 보냈느냐로 정해져요", 0, "www.example.com의 쿠키예요. 같은 사이트의 요청에는 모두 가요. 다른 사이트에서 링크를 누르면 Strict가 빠지고, 폼 POST나 fetch, 그림이면 None만 가요")
grid(f, 82, [("같은 사이트의 요청", (G, G, G)), ("다른 사이트에서 링크", (N, G, G)), ("다른 사이트에서 폼 POST", (N, N, G)), ("다른 사이트의 fetch, 그림", (N, N, G))], ("Strict", "Lax", "None"), 236, 460)
f.done()

f = Net("14-04", "범위", "어디까지 나눠 쓰나요", 0, "Domain을 적은 쿠키는 example.com의 모든 이름이 함께 봐요. localStorage는 www.example.com 안에서만, sessionStorage는 그 탭 안에서만 보여요")
f.panel(24, 70, 672, 214, "사이트: example.com", tone="shared"); f.text(676, 97, "Domain을 적은 쿠키", 15, "shared", True, "end")
f.panel(48, 118, 624, 146, "출처: https://www.example.com", tone="main"); f.text(652, 145, "localStorage", 15, "main", True, "end")
f.box(72, 170, 576, 72, "탭 하나", sub="sessionStorage", tone="good", size=16)
f.done()

f = Net("14-04", "속성마다_막는_것", "속성 하나가 한 가지를 막아요", 0, "HttpOnly는 자바스크립트가 읽는 것을, Secure는 http로 나가는 것을, SameSite는 다른 사이트의 요청에 실리는 것을, __Host- 이름은 옆 도메인이 덮어쓰는 것을 막아요")
f.match(72, [("HttpOnly", "document.cookie", "안 보임", "good"), ("Secure", "http://www.example.com/", "안 감", "good"), ("SameSite=Lax", "다른 사이트의 폼 POST", "안 감", "good"), ("__Host- 이름", "Set-Cookie: __Host-b=1; … [[Domain=example.com]]", "거절", "good")], ("적은 것", "막는 것", "결과"), (134, 400, 80))
f.done()

f = Net("14-04", "제삼자", "끼워진 화면의 쿠키", 0, "example.net에 끼운 www.example.com의 화면이 준 쿠키예요. 제3자 쿠키를 막은 브라우저에서도 Partitioned를 적은 쿠키는 다시 와요")
grid(f, 82, [("SameSite=None", (("다시 옴", "good"), ("안 옴", "bad"))), ("Partitioned도 적음", (("다시 옴", "good"), ("다시 옴", "good")))], ("보통 크롬", "제3자 쿠키를 막은 크롬"), 200, 496)
f.done()

f = Net("14-04", "합친_그림", "로그인 쿠키 하나의 일생", 0, "로그인하면 서버가 __Host- 이름과 HttpOnly, Secure, SameSite=Lax를 붙인 쿠키를 줘요. 다음 요청부터 브라우저가 저절로 싣고, 로그아웃하면 서버가 지워요")
for x, a, b, tone in ((24, "로그인", "서버가 만듦", "main"), (200, "저장", "규칙에 맞는 것만", "good"), (376, "다음 요청", "보낸 곳을 보고 실음", "good"), (552, "로그아웃", "서버 기록도 지움", "shared")):
    f.box(x, 118, 144, 62, a, sub=b, tone=tone, size=15)
    if x < 552: f.arrow(x + 147, 149, x + 173, 149, "", tone="rest")
f.box(24, 72, 672, 32, "", tone="plain"); f.code(38, 93, "Set-Cookie: __Host-session=…; Path=/; Secure; HttpOnly; SameSite=Lax", "main")
f.done()
