"""18-07 스프링의 HTTP 클라이언트. 값은 _examples/18-07 실습에서 2026-12-24에 본 것이에요(Spring Boot 4.2.1, JDK 25)."""
from netfig import Net

f = Net("18-07", "대표", "코드가 보는 겉과 소켓을 여는 속이 달라요", 286, "위는 코드가 쓰는 RestClient, HTTP Interface, WebClient, RestTemplate이고, 아래는 실제로 연결하는 JDK HttpClient, Apache HttpClient, Reactor Netty, HttpURLConnection이에요")
f.panel(24, 62, 672, 88, "겉: 코드가 부르는 모양", "main"); f.panel(24, 182, 672, 88, "속: 연결하는 엔진", "shared")
for i, (a, b) in enumerate((("RestClient", "JDK HttpClient"), ("HTTP Interface", "Apache HttpClient"), ("WebClient", "Reactor Netty"), ("RestTemplate", "HttpURLConnection"))):
    x = 40 + i * 162; f.box(x, 96, 152, 40, a, tone="main", size=15); f.box(x, 216, 152, 40, b, tone="shared", size=13)
f.arrow(360, 152, 360, 180, "", tone="rest"); f.text(376, 171, "갈아 끼움", 14, "rest", True)
f.done()

f = Net("18-07", "엔진", "RestClient의 엔진만 바꿨을 때 보낸 헤더", 0, "같은 코드인데 jdk는 h2c로 올리자는 헤더를, reactor는 gzip을 받겠다는 헤더를, simple은 keep-alive만 보내요")
f.match(70, [("jdk", "Upgrade: [[h2c]]", "HTTP/2로 바꾸자고 물음", "shared"), ("reactor", "accept-encoding: [[gzip]]", "압축을 풀어 줌", "good"), ("simple", "User-Agent: [[Java/25.0.5.1]]", "옛 HttpURLConnection", "rest")], ("엔진", "눈에 띄는 헤더", "뜻"), (104, 330, 190), mono=True)
f.done()

f = Net("18-07", "주소", "id에 1/../../admin?all=true를 넣으면", 0, "글자를 이어 붙이면 admin 주소가 되고, 자리에 넣으면 특수 글자가 바뀌어 한 조각으로 남아요")
f.match(70, [("이어 붙임", "GET /bikes/1/[[../../admin]]?all=true", "다른 주소를 부름", "bad"), ("자리에 넣음", "GET /bikes/1[[%2F]]..[[%2F]]..[[%2F]]admin…", "한 조각의 id", "good")], ("넣는 법", "보낸 첫 줄", "뜻"), (104, 360, 160), mono=True)
f.done()

f = Net("18-07", "실패", "서버가 404와 302로 답했을 때", 0, "Java HttpClient는 상태 코드를 그대로 주고, 스프링의 클라이언트는 404에 예외를 던지고 302를 따라가요")
f.grid(70, [("Java HttpClient", [("404를 돌려줌", "rest"), ("302를 돌려줌", "rest")]), ("RestTemplate", [("예외", "bad"), ("따라감", "good")]), ("RestClient", [("예외", "bad"), ("따라감", "good")]), ("WebClient", [("예외", "bad"), ("따라감", "good")])], ("404", "302"), x=170, w=520)
f.done()
