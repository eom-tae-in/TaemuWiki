"""14-01 브라우저의 구조와 연결 관리. 값은 _examples/14-01 실습에서 2026-12-24에 본 것이에요(Chrome 161, nginx 1.29.8)."""
from netfig import Net

f = Net("14-01", "대표", "화면은 서버와 직접 말하지 않아요", 0, "크롬은 여러 프로세스로 나뉘어요. 사이트마다 화면 프로세스가 따로 있고, 서버와 말하는 것은 네트워크 서비스 하나예요")
f.panel(24, 66, 500, 196, "크롬", tone="plain")
f.box(44, 104, 190, 60, "화면 프로세스", sub="example.com", tone="main", size=15); f.box(44, 182, 190, 60, "화면 프로세스", sub="example.net", tone="shared", size=15)
f.box(330, 120, 176, 106, "네트워크 서비스", sub="연결, 캐시, 쿠키", tone="good", size=15)
f.arrow(238, 134, 326, 158, "", tone="main"); f.arrow(238, 212, 326, 190, "", tone="shared")
f.box(596, 138, 100, 70, "서버", tone="plain", size=16); f.arrow(510, 173, 592, 173, "", tone="good")
f.done()

f = Net("14-01", "프로세스", "사이트가 다르면 프로세스도 달라요", 0, "www.example.com 화면에 같은 사이트의 화면을 끼우면 프로세스가 늘지 않고, 다른 사이트의 화면을 끼우면 하나 늘어요")
f.match(72, [("같은 사이트", '<iframe src="https://[[img.example.com]]/">', "+0", "good"), ("다른 사이트", '<iframe src="https://[[www.example.net]]/">', "+1", "shared")], ("끼운 화면", "실제 코드", "프로세스"), (124, 402, 88))
f.done()

f = Net("14-01", "연결_번호", "같은 색이 같은 연결이에요", 0, "같은 서버를 여섯 자리에서 불렀어요. 탭이 달라도 연결은 함께 쓰고, 쿠키를 안 보내는 요청, 다른 사이트의 화면, 시크릿 창은 따로 맺어요. HTTP/2에서는 api도 www의 연결을 함께 써요")
f.text(388, 82, "HTTP/1.1", 15, "plain", True, "middle"); f.text(592, 82, "HTTP/2", 15, "plain", True, "middle")
for i, (n, a, b) in enumerate((("탭 1에서 www", ("13", "main"), ("21", "main")), ("탭 2에서 www", ("13", "main"), ("21", "main")), ("탭 1에서 api, 쿠키 보냄", ("15", "good"), ("21", "main")),
                               ("탭 1에서 api, 쿠키 안 보냄", ("16", "shared"), ("23", "shared")), ("example.net에서 api", ("19", "plan"), ("24", "plan")), ("시크릿 창에서 www", ("20", "rest"), ("26", "rest")))):
    y = 94 + i * 46; f.text(24, y + 24, n, 15, "plain", i < 0)
    for x, (v, tone) in ((294, a), (498, b)): f.box(x, y, 188, 38, v + "번 연결", tone=tone, size=15)
f.done()

f = Net("14-01", "캐시", "같은 파일을 두 번 받아요", 0, "10분 동안 다시 써도 되는 img.example.com/logo를 세 화면에서 불렀어요. 같은 사이트인 www와 api는 하나를 나눠 쓰고, 다른 사이트는 서버에서 다시 받아요")
for y, n, r, tone in ((72, "www.example.com", "서버에서 받음", "main"), (128, "api.example.com", "캐시에서 꺼냄", "good"), (184, "www.example.net", "서버에서 받음", "shared")):
    f.box(24, y, 240, 44, n, tone="plain", size=15); f.arrow(268, y + 22, 420, y + 22, "logo", tone=tone); f.box(424, y, 272, 44, r, tone=tone, size=15)
f.done()

f = Net("14-01", "여섯_자리", "일곱 번째 탭이 안 열려요", 0, "HTTP/1.1에서 탭 여섯 개가 끝나지 않는 요청을 하나씩 잡고 있으면, 일곱 번째 탭은 3초를 기다려도 열리지 않아요. HTTP/2에서는 열려요")
for r, (n, last, tone) in enumerate((("HTTP/1.1", "기다림", "bad"), ("HTTP/2", "열림", "good"))):
    y = 72 + r * 62; f.text(24, y + 29, n, 15, "plain", True)
    for i in range(6): f.box(122 + i * 78, y, 70, 46, "탭 " + str(i + 1), tone="rest", size=14)
    f.box(598, y, 98, 46, last, tone=tone, size=15)
f.done()

f = Net("14-01", "합친_그림", "요청 하나가 나가기까지", 0, "화면 프로세스가 부탁하면 네트워크 서비스가 캐시를 보고, 다시 쓸 연결을 찾고, HTTP/1.1이면 여섯 자리가 찼는지 보고 나서 보내요")
for x, a, b, tone in ((24, "화면 프로세스", "부탁", "main"), (200, "캐시", "이 사이트의 것", "good"), (376, "연결 찾기", "쿠키, 사이트", "good"), (552, "자리", "여섯까지", "shared")):
    f.box(x, 82, 144, 62, a, sub=b, tone=tone, size=15)
    if x < 552: f.arrow(x + 147, 113, x + 173, 113, "", tone="rest")
f.arrow(272, 148, 272, 188, "", tone="good"); f.text(272, 208, "있으면 바로", 14, "good", False, "middle")
f.arrow(448, 148, 448, 188, "", tone="good"); f.text(448, 208, "있으면 다시 씀", 14, "good", False, "middle")
f.arrow(624, 148, 624, 188, "", tone="bad"); f.text(624, 208, "찼으면 기다림", 14, "bad", False, "middle")
f.done()
