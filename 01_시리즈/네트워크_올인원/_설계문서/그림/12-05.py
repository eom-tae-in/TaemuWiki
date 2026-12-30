"""12-05 HTTP 주요 헤더. 값은 _examples/12-05의 nginx 1.29와 Spring Boot 4.2.1, Chromium 159로 본 것이에요."""
from netfig import Net

# 대표
f = Net("12-05", "대표", "앱은 헤더로 받은 만큼만 우리 주소를 알아요", 0,
        "손님이 https://api.example.com을 불렀지만, 아무것도 안 넘기면 앱은 http://172.28.64.14:8080으로, Host만 넘기면 http로, 모두 넘기면 제대로 알아요")
f.match(70, [("안 넘김", "Host: 172.28.64.14:8080", "http://\n172.28.64.14:8080", "bad"),
             ("이름만", "Host: [[api.example.com]]", "http://\napi.example.com", "shared"),
             ("이름과 https", "Host: [[api.example.com]]\nX-Forwarded-Proto: [[https]]", "https://\napi.example.com", "good")],
        heads=("프록시가", "앱이 받은 헤더", "앱이 아는 우리 주소"))
f.done()

# 4.1 Host
f = Net("12-05", "이름으로_고르기", "주소가 같아도 Host가 다르면 다른 사이트예요", 0,
        "172.28.64.20 하나에 api와 shop이 함께 살고, 없는 이름은 맨 처음 적힌 api로 가요")
f.match(70, [("api", "GET / HTTP/1.1\nHost: [[api]].example.com", "자전거 API", "main"),
             ("shop", "GET / HTTP/1.1\nHost: [[shop]].example.com", "가게", "good"),
             ("모르는 이름", "GET / HTTP/1.1\nHost: [[none]].example.com", "자전거 API\n첫 번째 사이트", "shared")],
        heads=("부른 이름", "172.28.64.20으로 보낸 요청", "답한 곳"))
f.done()

# 4.2 Origin과 Referer
f = Net("12-05", "어디서_왔나", "우리 안에서는 다 알려 주고, 밖으로는 출처만 알려요", 0,
        "장바구니 https://shop.example.com/cart.html?coupon=7에서 갈 때 같은 사이트에는 전체 주소, 다른 사이트에는 출처만, http로는 아무것도 안 가요")
f.match(70, [("우리 가게로", "Referer: https://shop.example.com\n         [[/cart.html?coupon=7]]", "전체 주소", "shared"),
             ("다른 사이트로", "Referer: https://shop.example.com/", "출처만", "good"),
             ("http 사이트로", "(Referer 없음)", "안 알림", "good"),
             ("다른 곳에 POST", "Referer: https://shop.example.com/\n[[Origin]]: https://shop.example.com", "출처와 Origin", "main")],
        heads=("장바구니에서", "브라우저가 붙인 헤더", "알려 준 것"))
f.done()

# 5.1 어디까지 가나
f = Net("12-05", "어디까지_가나", "끝까지 가는 헤더와 옆 서버까지만 가는 헤더", 0,
        "Authorization과 X-Trace는 앱까지 가고, Connection과 Keep-Alive와 Upgrade와 TE는 프록시에서 끝나요")
f.panel(24, 62, 150, 206, "손님")
f.panel(285, 62, 150, 206, "프록시")
f.panel(546, 62, 150, 206, "앱")
for y, n, t in ((104, "Authorization", "good"), (138, "X-Trace", "good")):
    f.arrow(174, y, 546, y, "", tone=t); f.text(230, y - 6, n, 13, "good", True, "middle"); f.text(490, y - 6, n, 13, "good", True, "middle")
for y, n in ((178, "Connection"), (212, "Keep-Alive"), (246, "Upgrade")):
    f.arrow(174, y, 285, y, "", tone="shared"); f.text(230, y - 6, n, 13, "shared", True, "middle")
f.done()

# 6.1 프록시가 바꾸는 것
f = Net("12-05", "프록시를_지나면", "프록시는 새 요청을 만들어요", 0,
        "들어온 Host api.example.com과 X-Forwarded-Host evil.example이 나갈 때는 프록시가 적은 값으로 바뀌고 X-Forwarded-Proto가 생겨요")
f.text(24, 74, "받은 요청", 13, "rest", True); f.text(378, 74, "새로 쓴 요청", 13, "rest", True)
rows = (("Host: api.example.com", "Host: api.example.com", "good"),
        ("X-Forwarded-Host: evil.example", "X-Forwarded-Host: api.example.com", "shared"),
        ("Connection", "", "rest"),
        ("", "X-Forwarded-Proto: https", "main"))
for i, (a, b, t) in enumerate(rows):
    y = 86 + i * 40
    if a: f.box(24, y, 300, 32, a, tone="plain", size=13)
    if b: f.box(378, y, 318, 32, b, tone=t, size=13)
    if a and b: f.arrow(324, y + 16, 378, y + 16, "")
    f.text(351, y + 20, "버림" if not b else ("더함" if not a else ""), 13, t, True, "middle") if not (a and b) else None
f.done()

# 7 누가 읽나
f = Net("12-05", "누가_읽나", "요청 하나에 읽는 사람이 다른 쪽지가 섞여 있어요", 0,
        "Host는 프록시가, Connection은 바로 옆 서버가, Authorization과 Origin은 앱이, X-Forwarded-Proto는 프록시가 적어 앱이 읽어요")
f.message(62, [("프록시가 읽음", "사이트를 골라요", "Host: api.example.com", "main"),
               ("옆 서버가 읽음", "여기서 끝나요", "Connection: keep-alive", "shared"),
               ("앱이 읽음", "누구인지, 어디서 왔는지", "Authorization: Bearer mina\nOrigin: https://shop.example.com", "good"),
               ("프록시가 적고 앱이 읽음", "손님의 것은 버려요", "X-Forwarded-For: 172.28.64.100\nX-Forwarded-Proto: https", "plan")])
f.done()
