"""15-11 WebSocket 인증. 값은 _examples/15-11 실습에서 2026-12-24에 본 것이에요(Chrome 161, Spring Boot 4.2.1, nginx 1.29.8)."""
from netfig import Net

f = Net("15-11", "대표", "5초짜리 토큰으로 소켓을 열었더니", 0, "처음에만 확인한 소켓은 토큰이 끝난 뒤에도 계속 위치를 받았어요. 만료를 다시 본 소켓은 5초에 닫혔고, 3초에 새 토큰을 보낸 소켓은 이어졌어요")
f.spans(80, [("처음에만 확인", [(0, 5, "받음", "good"), (5, 9, "계속 받음", "bad")]), ("만료를 다시 봄", [(0, 5, "받음", "good"), (5, 6.4, "닫힘", "rest")]), ("새 토큰을 보냄", [(0, 3, "받음", "good"), (3, 9, "이어짐", "good")])], 9, x=150, w=530, ticks=(0, 3, 5, 9), unit="초")
f.done()

f = Net("15-11", "누가_여는가", "mina가 로그인한 채 다른 화면을 열면", 0, "아무나 받는 소켓은 우리 화면이 아닌 help와 다른 회사의 화면에도 mina로 열렸어요. Origin을 보는 소켓은 www.example.com만 받았어요")
f.grid(82, [("www.example.com", [("mina로 열림", "good"), ("mina로 열림", "good")]), ("help.example.com", [("mina로 열림", "bad"), ("403", "good")]), ("www.example.net", [("SameSite에 달림", "bad"), ("403", "good")])], ("Origin을 안 봄", "Origin을 봄"), 190, 506)
f.done()

f = Net("15-11", "주소에_적으면", "주소에 적은 것은 기록에 남아요", 0, "토큰을 주소에 적으면 nginx 기록에 그대로 남고 다시 써도 통해요. 한 번만 쓰는 표는 기록에 남아도 두 번째는 안 통해요")
f.match(72, [("토큰", "GET /ws/query?token=[[eyJhbGciOi…]]", "또 통함", "bad"), ("한 번 쓰는 표", "GET /ws/query?ticket=[[66a3a7fa…]]", "닫힘", "good")], ("넣은 것", "nginx의 기록", "주워서 쓰면"), (140, 370, 110))
f.done()
