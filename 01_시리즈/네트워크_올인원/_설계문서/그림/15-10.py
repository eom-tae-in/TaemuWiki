"""15-10 게이트웨이 인증과 서비스 간 인증. 값은 _examples/15-10 실습에서 2026-12-24에 본 것이에요(nginx 1.29.8, Spring Boot 4.2.1)."""
from netfig import Net

f = Net("15-10", "대표", "한 걸음마다 그 서비스용 토큰을 들고 가요", 0, "mina가 api용 토큰으로 게이트웨이에 와요. 게이트웨이는 bikes용 토큰으로 바꿔 넘기고, bikes는 stock용 토큰으로 바꿔서 불러요. 이름은 끝까지 mina예요")
for x, name, tone in ((24, "mina", "main"), (208, "게이트웨이", "plan"), (392, "bikes", "good"), (576, "stock", "good")):
    f.box(x, 116, 120, 60, name, tone=tone, size=16)
for x, a, tone in ((176, "api용", "main"), (360, "bikes용", "plan"), (544, "stock용", "good")):
    f.arrow(x - 28, 146, x + 28, 146, "", tone=tone); f.text(x, 100, a, 14, tone, True, "middle")
f.done()

f = Net("15-10", "헤더_위조", "X-User: boss를 직접 적어 보냈더니", 0, "토큰 없이 X-User 헤더에 boss를 적어 보냈어요. 헤더를 그대로 넘기는 문과, 문을 건너뛴 길에서는 boss가 됐어요. 덮어쓰는 문과 서명을 보는 서비스는 401을 줬어요")
f.match(72, [("그대로 넘기는 문", "mina → 문 → bikes", "boss님", "bad"), ("덮어쓰는 문", "mina → [[문]] → bikes", "401", "good"), ("문을 건너뜀", "안쪽의 누군가 → bikes", "boss님", "bad"), ("서명을 보는 bikes", "안쪽의 누군가 → [[bikes]]", "401", "good")], ("방법", "지나간 길", "답"), (170, 330, 130))
f.done()

f = Net("15-10", "토큰_두_장", "문에서 토큰이 바뀌어요", 0, "바깥 토큰은 auth.example.com이 api.example.com용으로 준 것이고 권한이 들어 있어요. 안쪽 토큰은 inner가 bikes용으로 2분만 쓰게 준 것이에요")
f.grid(82, [("준 곳 iss", [("auth.example.com", "main"), ("inner", "plan")]), ("받을 곳 aud", [("api.example.com", "main"), ("bikes", "plan")]), ("수명", [("5분", "main"), ("2분", "plan")])], ("바깥 토큰", "안쪽 토큰"), 150, 546)
f.done()

f = Net("15-10", "바꿔서_부르기", "bikes가 stock을 부를 때", 0, "bikes가 받은 토큰을 그대로 넘기면 받을 곳이 bikes라 stock이 401을 줘요. stock용으로 바꾸면 200이고, 누가 대신 불렀는지도 들어 있어요")
f.match(72, [("그대로 넘기기", "sub=mina aud=[[bikes]]", "401", "bad"), ("바꿔서 넘기기", "sub=mina aud=[[stock]] act=bikes", "200", "good")], ("방법", "stock이 받은 토큰", "답"), (150, 370, 100))
f.done()
