"""18-08 HTTP 커넥션 풀. 값은 _examples/18-08 실습에서 2026-12-24에 본 것이에요(Spring Boot 4.2.1, JDK 25)."""
from netfig import Net

f = Net("18-08", "대표", "부탁은 20개, 상대에게 가는 연결은 5개", 250, "호출 20개 가운데 5개만 풀에서 연결을 빌려 나가고, 15개는 풀 앞에서 기다려요")
f.panel(24, 64, 236, 160, "풀 앞에서 기다림", "bad"); f.panel(290, 64, 190, 160, "풀", "main"); f.box(560, 104, 136, 80, "결제 서버", tone="shared", size=17)
for i in range(15): f.box(40 + (i % 5) * 42, 98 + (i // 5) * 40, 36, 32, "", tone="bad")
for i in range(5): f.box(308, 96 + i * 25, 154, 20, f"연결 {i + 1}", tone="main", size=13); f.line(466, 106 + i * 25, 556, 120 + i * 12, "main", width=2)
f.arrow(262, 144, 288, 144, "", tone="rest")
f.done()

f = Net("18-08", "엔진별", "1초 걸리는 호출 20개를 함께 부탁하면", 0, "Apache HttpClient는 연결 5개로 4,116ms, Reactor Netty는 20개로 1,488ms, JDK는 1,193ms, HttpURLConnection은 1,061ms예요")
f.bars(72, [("Apache", 4116, "4,116ms, 연결 5개", "bad"), ("Reactor Netty", 1488, "1,488ms, 연결 20개", "good"), ("JDK", 1193, "1,193ms, 연결 20개", "good"), ("simple", 1061, "1,061ms, 연결 20개", "rest")], 4116, x=140, w=400)
f.done()

f = Net("18-08", "엇갈림", "쉬던 연결을 상대가 닫는 순간에 부탁하면", 270, "상대가 쉬는 연결을 닫는 FIN과 내가 보낸 POST가 길에서 엇갈려서, 상대는 RST로 답하고 나는 결제가 됐는지 몰라요")
f.lanes("우리 앱", "결제 서버", 62, 250, 3.4, xl=200, xr=520)
f.mark(2, "POST /pay를 보냄", "left", "main", True); f.mark(0, "쉰 지 60초, 닫음", "right", "shared", True)
f.send(2, 20, "", "main"); f.send(0, 20, "", "shared", back=True); f.mark(24, "모르는 연결", "right", "bad", True); f.send(24, 14, "RST", "bad", back=True)
f.done()

f = Net("18-08", "새는_연결", "답을 닫지 않는 코드로 여섯 번 부르면", 0, "다섯 번까지는 1ms쯤에 성공하고, 여섯 번째는 연결을 못 빌려 500ms 뒤에 실패해요")
f.grid(70, [("부탁 1~5", [("1ms쯤, 성공", "good"), ("돌려주지 않음", "bad")]), ("부탁 6", [("501ms 뒤 실패", "bad"), ("빌릴 것이 없음", "bad")])], ("결과", "연결"), x=140, w=556)
f.done()
