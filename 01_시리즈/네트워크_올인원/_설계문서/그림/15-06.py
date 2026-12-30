"""15-06 OAuth 2.0. 값은 _examples/15-06 실습에서 2026-12-24에 본 것이에요(Spring Boot 4.2.1의 인가 서버, Chrome 161)."""
from netfig import Net

f = Net("15-06", "대표", "비밀번호 대신 할 수 있는 일이 적힌 토큰을 줘요", 0, "mina는 비밀번호를 토큰 서버에만 넣어요. 정비소는 비밀번호를 모르는 채로 자전거를 읽을 수 있는 토큰만 받아 API에 보여 줘요")
f.box(24, 86, 130, 62, "mina", tone="main", size=17); f.box(270, 86, 180, 62, "토큰 서버", sub="auth.example.com", tone="shared", size=16)
f.arrow(158, 117, 266, 117, "비밀번호", tone="main")
f.box(270, 226, 180, 62, "정비소 앱", sub="www.example.net", tone="plan", size=16); f.arrow(360, 152, 360, 222, "", tone="good"); f.text(374, 192, "토큰: 자전거 읽기만", 15, "good", True)
f.box(546, 226, 150, 62, "자전거 API", sub="api.example.com", tone="good", size=16); f.arrow(454, 257, 542, 257, "토큰", tone="good")
f.done()

f = Net("15-06", "앞길과_뒷길", "주소창에는 코드만 지나가요", 0, "브라우저를 거치는 길에는 한 번 쓰고 버리는 코드가 지나가요. 토큰은 정비소의 서버가 토큰 서버에 직접 물어 받아요")
f.match(72, [("브라우저", "/authorized?[[code]]=jktK49m7ulyt…", "기록에 남음", "shared"), ("서버끼리", "POST /oauth2/token → [[access_token]]", "안 보임", "good")], ("지나는 길", "지나가는 것", "남에게"), (110, 390, 130))
f.done()

f = Net("15-06", "PKCE", "코드를 훔쳐도 처음 값을 모르면 못 바꿔요", 0, "코드를 토큰으로 바꿀 때 처음에 만든 비밀 값을 함께 내요. 없거나 다르면 400이고, 맞아도 두 번째는 400이에요")
f.match(72, [("훔친 코드", "code_verifier 없음", "400", "good"), ("훔친 코드", "code_verifier=[[지어낸 값]]", "400", "good"), ("정비소", "code_verifier=처음에 만든 값", "200, 토큰", "main"), ("한 번 더", "같은 code, 같은 값", "400", "good")], ("누가", "함께 낸 것", "답"), (130, 370, 130))
f.done()
