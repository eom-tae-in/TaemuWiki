"""14-11 Service Worker와 PWA. 값은 _examples/14-11 실습에서 2026-12-24에 본 것이에요(Chrome 161, 왕복 50ms)."""
from netfig import Net

f = Net("14-11", "대표", "화면과 서버 사이에 내 코드가 서 있어요", 0, "화면이 보낸 요청을 서비스 워커가 받아서, 담아 둔 것이 있으면 캐시에서, 없으면 서버에서 가져와 돌려줘요. 선이 끊겨도 캐시의 것은 열려요")
f.box(24, 104, 150, 66, "화면", sub="www.example.com", tone="now", size=16); f.box(256, 104, 170, 66, "서비스 워커", sub="브라우저 안의 내 코드", tone="plan", size=16)
f.box(546, 72, 150, 56, "캐시", sub="두 번째부터 11ms", tone="good", size=15); f.box(546, 146, 150, 56, "서버", sub="첫 방문 218ms", tone="shared", size=15)
f.arrow(178, 137, 252, 137, "요청", tone="main"); f.arrow(430, 124, 542, 102, "", tone="good"); f.text(484, 100, "있으면", 13, "good", False, "middle")
f.arrow(430, 150, 542, 174, "", tone="shared"); f.text(484, 184, "없으면", 13, "shared", False, "middle")
f.done()

A, B = ("v1", "rest"), ("v2", "good")
f = Net("14-11", "새_판", "새 판은 바로 안 보여요", 0, "v2를 배포한 뒤예요. 그냥 두면 세 번을 다시 열어도 v1이고 탭을 닫았다 열어야 v2예요. skipWaiting을 부르면 두 번째로 다시 열 때 v2예요")
f.grid(82, [("다시 열기", (A, A)), ("또 다시 열기", (A, B)), ("세 번째로 열기", (A, B)), ("탭을 닫고 새로 열기", (B, B))], ("그냥 둠", "skipWaiting()"), 210, 486)
f.done()

f = Net("14-11", "합친_그림", "담는 것마다 방법이 달라요", 0, "이름에 해시가 든 파일은 캐시부터 봐요. 화면의 HTML은 서버부터 가고 실패하면 캐시를 써요. 잔액이나 주문 같은 API는 담지 않아요")
for x, a, b, c, t in ((24, "app.3f2a.js", "안 바뀌는 파일", "캐시부터", "good"), (254, "화면의 HTML", "바뀌는 것", "서버부터, 끊기면 캐시", "plan"), (484, "/api/orders", "지금 값이 중요한 것", "담지 않음", "shared")):
    f.box(x, 74, 212, 64, a, sub=b, tone="plain", size=15); f.arrow(x + 106, 142, x + 106, 170, "", tone="rest"); f.box(x, 174, 212, 50, c, tone=t, size=16)
f.done()
