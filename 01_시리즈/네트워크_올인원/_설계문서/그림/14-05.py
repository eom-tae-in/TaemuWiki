"""14-05 동일 출처 정책. 값은 _examples/14-05 실습에서 2026-12-24에 본 것이에요(Chrome 161, nginx 1.29.8)."""
from netfig import Net

f = Net("14-05", "대표", "보내기와 보여 주기는 되고, 읽기만 막혀요", 0, "https://api.example.com의 화면이 https://www.example.com의 것을 써 봤어요. 폼으로 보내기와 그림으로 보여 주기는 되고, fetch로 내용을 읽는 것은 막혀요")
f.match(72, [("보내기", "<form method=post action=…>", "감", "good"), ("보여 주기", "<img src=…>", "보임", "good"), ("읽기", "fetch(…).then(r => r.text())", "막힘", "bad")], ("하는 일", "다른 출처로", "결과"), (134, 400, 80))
f.done()

f = Net("14-05", "막히는_자리", "막는 것은 서버가 아니라 브라우저예요", 0, "화면의 스크립트가 fetch로 요청하면 서버까지 가고 200과 답이 돌아와요. 브라우저가 그 답을 스크립트에 넘기지 않아요")
f.box(24, 78, 150, 64, "화면의 스크립트", sub="api.example.com", tone="main", size=15)
f.box(285, 78, 150, 64, "브라우저", tone="now", size=16)
f.box(546, 78, 150, 64, "서버", sub="www.example.com", tone="shared", size=16)
f.arrow(180, 94, 279, 94, "fetch", tone="main"); f.arrow(441, 94, 540, 94, "GET /me.json", tone="main")
f.arrow(540, 128, 441, 128, "", tone="good"); f.text(490, 148, "200, 내용", 13, "good", False, "middle")
f.line(279, 128, 232, 128, tone="bad"); f.text(228, 134, "✕", 18, "bad", True, "middle"); f.text(228, 156, "안 넘겨줌", 13, "bad", False, "middle")
f.done()

f = Net("14-05", "출처와_사이트", "출처는 셋을 다 보고, 사이트는 덜 봐요", 0, "https://www.example.com:443/bikes에서 출처는 https, www.example.com, 443이 모두 같아야 해요. 사이트는 https와 example.com만 봐요. 경로는 둘 다 안 봐요")
xs = ((24, 100, "https"), (134, 100, "www."), (234, 180, "example.com"), (424, 100, ":443"), (534, 162, "/bikes"))
for i, (x, w, t) in enumerate(xs): f.box(x, 72, w, 46, t, tone="plain" if i < 4 else "rest", size=16)
f.text(24, 146, "출처", 15, "main", True); f.text(24, 194, "사이트", 15, "shared", True)
for x, w in ((24, 100), (134, 280), (424, 100)): f.box(x, 154, w, 14, "", tone="main")
for x, w in ((24, 100), (234, 180)): f.box(x, 202, w, 14, "", tone="shared")
f.done()

O, X = ("같음", "good"), ("다름", "bad")
f = Net("14-05", "견주기", "https://www.example.com과 견주면", 0, "포트만 다른 www.example.com:8443과 이름 앞이 다른 api.example.com은 출처는 다르고 사이트는 같아요. www.example.net은 둘 다 달라요")
f.grid(84, [("https://www.example.com/me", (O, O)), ("https://www.example.com:8443", (X, O)), ("https://api.example.com", (X, O)), ("https://www.example.net", (X, X))], ("출처", "사이트"), 316, 380)
f.done()

f = Net("14-05", "합친_그림", "다른 출처의 것이 필요할 때", 0, "서버의 답을 읽으려면 서버가 CORS로 허락해요. 끼운 화면과는 postMessage로 말해요. 우리 화면을 남이 못 끼우게 하려면 frame-ancestors, 우리 그림을 남이 못 쓰게 하려면 Cross-Origin-Resource-Policy를 적어요")
f.text(24, 84, "열기", 15, "good", True); f.text(24, 226, "닫기", 15, "bad", True)
for x, y, a, b, t in ((90, 66, "답을 읽게", "Access-Control-Allow-Origin", "good"), (398, 66, "끼운 화면과 말하기", "postMessage", "good"), (90, 208, "못 끼우게", "frame-ancestors", "bad"), (398, 208, "그림을 못 쓰게", "Cross-Origin-Resource-Policy", "bad")):
    f.box(x, y, 298, 64, a, sub=b, tone=t, size=16)
f.box(90, 142, 606, 54, "브라우저의 기본: 보내기와 보여 주기는 됨, 읽기는 막힘", tone="plain", size=15)
f.done()
