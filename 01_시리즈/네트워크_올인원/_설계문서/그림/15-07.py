"""15-07 OpenID Connect와 SSO. 값은 _examples/15-07 실습에서 2026-12-24에 본 것이에요(Spring Boot 4.2.1, Chrome 161)."""
from netfig import Net

f = Net("15-07", "대표", "비밀번호는 한 곳에만, 로그인은 여러 화면에", 0, "가게에서 로그인할 때 토큰 서버에 비밀번호를 넣었어요. 고객센터는 토큰 서버가 이미 mina를 알아서 비밀번호 없이 들어가요")
f.box(262, 76, 196, 62, "토큰 서버", sub="mina를 기억함", tone="shared", size=16)
f.box(24, 210, 196, 62, "가게", sub="www.example.com", tone="main", size=16); f.box(500, 210, 196, 62, "고객센터", sub="help.example.com", tone="good", size=16)
f.arrow(122, 206, 258, 122, "", tone="main"); f.text(150, 150, "비밀번호", 15, "main", True, "end")
f.arrow(598, 206, 462, 122, "", tone="good"); f.text(570, 150, "안 물음", 15, "good", True)
f.done()

f = Net("15-07", "두_토큰", "ID 토큰은 화면이, 접근 토큰은 API가 봐요", 0, "두 토큰은 받을 곳이 달라요. ID 토큰을 API에 보내면 받을 곳이 가게라서 401이에요")
f.match(72, [("ID 토큰", '"aud":[["shop"]]\n"auth_time", "nonce"', "API는 401", "bad"), ("접근 토큰", '"aud":[["https://api.example.com"]]\n"scope"', "API는 200", "good")], ("토큰", "담긴 것", "API에 보내면"), (130, 370, 130))
f.done()

f = Net("15-07", "로그아웃", "어디까지 로그아웃할까요", 0, "가게에서 로그아웃했어요. 가게만 끝내면 가게를 다시 열 때 비밀번호 없이 들어가요. 토큰 서버까지 끝내면 비밀번호를 물어요. 어느 쪽이든 고객센터는 그대로예요")
f.grid(82, [("가게를 다시 열면", [("그냥 들어감", "bad"), ("비밀번호를 물음", "good")]), ("고객센터는", [("그대로", "rest"), ("그대로", "rest")])], ("가게만 끝냄", "토큰 서버도 끝냄"), 170, 526)
f.done()
