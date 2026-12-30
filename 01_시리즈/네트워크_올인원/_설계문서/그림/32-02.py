"""32-02 공공자전거 전체 아키텍처. 시간은 _examples/32-02의 hops로 잰 것, 꺼 본 결과는 without으로 본 것이에요."""
from netfig import Net

f = Net("32-02", "대표", "빌리기 한 번에 열 곳이 일해요", 0, "로드밸런서, 게이트웨이, 대여 서비스, 지자체, DB는 손님이 기다리고, Kafka와 그 뒤의 일은 답을 준 다음에 해요")
f.panel(24, 74, 672, 152, "손님이 기다리는 다섯 곳: 40ms", "main")
for i, t in enumerate(("로드밸런서", "게이트웨이", "대여 서비스")):
    f.box(42 + i * 168, 126, 126, 52, t, tone="main", size=15); f.arrow(170 + i * 168, 152, 206 + i * 168, 152, "")
f.box(546, 104, 132, 44, "지자체", tone="rest", size=15); f.box(546, 162, 132, 44, "DB", tone="main", size=15)
f.panel(24, 244, 672, 152, "답을 준 뒤에 일하는 다섯 곳", "shared")
f.box(42, 296, 110, 52, "Kafka", tone="shared", size=15); f.arrow(156, 322, 186, 322, ""); f.box(190, 296, 126, 52, "뒷일 앱", tone="shared", size=15)
f.arrow(320, 306, 356, 294, ""); f.arrow(320, 338, 356, 352, "")
f.box(360, 274, 132, 44, "Redis", tone="shared", size=15); f.arrow(496, 296, 542, 296, ""); f.box(546, 274, 132, 44, "지도 서버", tone="shared", size=15); f.box(360, 332, 132, 44, "휴대폰 알림", tone="rest", size=15)
f.done()

f = Net("32-02", "층", "손님에게서 저장소까지 네 층", 0, "위에서 아래로 문, 앱, 저장소가 있고 우리 것이 아닌 서버가 따로 있어요")
f.panel(24, 74, 672, 88, "문", "main"); f.panel(24, 176, 672, 88, "앱", "plan"); f.panel(24, 278, 400, 88, "저장소", "good"); f.panel(438, 278, 258, 88, "우리 것이 아닌 서버", "rest")
for i, t in enumerate(("CloudFront", "로드밸런서(ALB)", "게이트웨이")): f.box(42 + i * 216, 106, 202, 42, t, tone="main", size=15)
for i, t in enumerate(("회원", "대여소", "대여", "뒷일", "지도")): f.box(42 + i * 129, 208, 118, 42, t, tone="plan", size=15)
for i, t in enumerate(("MariaDB", "Redis", "Kafka")): f.box(42 + i * 124, 310, 114, 42, t, tone="good", size=15)
for i, t in enumerate(("지자체", "결제", "FCM")): f.box(452 + i * 79, 310, 72, 42, t, tone="rest", size=14)
f.done()

f = Net("32-02", "시간", "답은 40ms에, 알림은 113ms에", 0, "빌리기 한 번의 시간표예요. 지자체가 21ms로 가장 길고, Kafka로 가는 일은 답을 준 뒤에 시작해요")
f.spans(96, rows=[("게이트웨이", [(0, 39.5, "", "main")]), ("대여 서비스", [(5.3, 37.8, "", "main")]), ("지자체", [(9.8, 30.9, "21ms", "rest")]), ("DB에 적기", [(33.2, 36.1, "", "main")]),
                  ("Kafka", [(36.1, 72.8, "차례를 기다림", "wait"), (72.8, 74.9, "", "shared")]), ("휴대폰 알림", [(82.5, 113.4, "31ms", "shared")])], end=120, x=130, w=560, ticks=(0, 40, 80, 120), unit="ms")
f.shapes.append(f'<path d="M{130 + 560 * 40 / 120:.0f} 84V330" stroke="#16803c" stroke-width="2" stroke-dasharray="5 4"/>'); f.text(130 + 560 * 40 / 120 + 8, 88, "손님이 답을 받음", 14, "good", True)
f.done()

f = Net("32-02", "끄기", "하나씩 꺼 보면", 0, "초록은 됨, 주황은 느려짐, 빨강은 안 됨이에요")
O, S, X = ("됨", "good"), ("0.3초", "shared"), ("안 됨", "bad")
f.grid(82, rows=[("Redis", [O, S, O, O]), ("Kafka", [O, O, O, O]), ("뒷일 앱", [O, O, O, O]), ("지도 서버", [O, O, O, O]), ("회원 서비스", [X, O, O, O]), ("대여소 서비스", [O, X, O, O]), ("대여 서비스", [O, O, X, X]), ("지자체와 결제", [O, O, X, ("1초", "shared")]), ("게이트웨이", [X, X, X, X]), ("DB", [X, X, X, X])],
       heads=("로그인", "보기", "빌리기", "반납"), x=140, w=552, h=30, size=14)
f.done()

f = Net("32-02", "연결", "빌리기 한 번에 새로 맺은 연결은 하나", 0, "휴대폰과 로드밸런서 사이만 새로 맺고, 나머지는 이미 있던 연결을 다시 써요")
f.box(24, 96, 96, 50, "휴대폰", tone="plain", size=15); f.arrow(124, 121, 226, 121, "새로 맺음"); f.box(230, 96, 110, 50, "로드밸런서", tone="main", size=15); f.arrow(344, 121, 386, 121, ""); f.box(390, 96, 110, 50, "게이트웨이", tone="main", size=15); f.arrow(504, 121, 546, 121, ""); f.box(550, 96, 142, 50, "대여 서비스", tone="main", size=15)
f.shapes.append('<path d="M344 164V174H692V164" stroke="#2563eb" stroke-width="2" fill="none"/>'); f.text(518, 196, "있던 연결을 다시 씀: DB, 지자체, Kafka까지 모두", 14, "main", True, "middle")
f.done()

f = Net("32-02", "암호화", "손님의 TLS는 CloudFront에서 끝나요", 0, "휴대폰에서 CloudFront, CloudFront에서 로드밸런서는 따로 잠그고, 그 뒤는 평문이고, 바깥 회사로 나갈 때 다시 잠가요")
for i, (t, s, c) in enumerate((("휴대폰", "", "plain"), ("CloudFront", "TLS 끝", "main"), ("ALB", "TLS 끝", "main"), ("게이트웨이", "", "plan"), ("대여", "", "plan"), ("지자체", "", "rest"))):
    f.box(24 + i * 116, 96, 92, 52, t, s, tone=c, size=14)
for i, (t, c) in enumerate((("TLS", "good"), ("TLS", "good"), ("평문", "shared"), ("평문", "shared"), ("TLS", "good"))):
    x = 118 + i * 116; f.arrow(x, 122, x + 20, 122, ""); f.text(x + 10, 172, t, 14, c, True, "middle")
f.done()

f = Net("32-02", "연결_수", "DB에 붙은 연결", 0, "안 쓰는 앱까지 풀을 만들어 예순 개였고, 빼고 나니 마흔 개예요")
f.bars(78, rows=[("모두 같은 설정", 60, "60개", "bad"), ("안 쓰는 앱은 뺌", 40, "40개", "good")], most=60, x=160, w=440, h=32, gap=10)
f.done()

f = Net("32-02", "이름", "X-User: jun을 적어 보내면", 0, "게이트웨이를 지나면 토큰의 이름으로 덮어써지고, 앱을 바로 부르면 적은 이름이 그대로 통해요")
f.text(24, 118, "문으로", 15, "plain", True); f.box(110, 92, 150, 44, "X-User: jun", tone="bad", size=15); f.arrow(264, 114, 300, 114, ""); f.box(304, 92, 130, 44, "게이트웨이", tone="main", size=15); f.arrow(438, 114, 474, 114, ""); f.box(478, 92, 214, 44, "mina의 대여로 적힘", tone="good", size=15)
f.text(24, 188, "바로", 15, "plain", True); f.box(110, 162, 150, 44, "X-User: jun", tone="bad", size=15); f.arrow(264, 184, 474, 184, ""); f.box(478, 162, 214, 44, "jun의 대여로 적힘", tone="bad", size=15)
f.done()

f = Net("32-02", "잡는_시간", "DB 연결 하나를 붙잡는 시간", 0, "지자체에 묻고 나서 트랜잭션을 열면 3ms, 먼저 열고 물으면 28ms예요")
f.spans(76, rows=[("묻고 나서 열기", [(8.1, 9.3, "", "good"), (33.2, 36.1, "", "good")]), ("열고 나서 묻기", [(8.1, 36.1, "28ms", "bad")]), ("지자체", [(9.8, 30.9, "답을 기다림", "wait")])], end=40, x=140, w=550, ticks=(0, 10, 20, 30, 40), unit="ms")
f.done()
