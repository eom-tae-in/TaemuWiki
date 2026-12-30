"""14-08 XSS와 CSP. 값은 _examples/14-08 실습에서 2026-12-24에 본 것이에요(Chrome 161, nginx 1.29.8)."""
from netfig import Net

f = Net("14-08", "대표", "같은 댓글도 넣는 방법에 따라 코드가 돼요", 0, "나쁜 댓글 하나를 innerHTML로 넣으면 그 안의 코드가 돌고, textContent로 넣으면 글자 그대로 보여요")
f.box(24, 72, 672, 34, "", tone="bad"); f.code(38, 94, "댓글: <img src=x onerror=\"document.title='남의 코드가 돎'\">", "bad")
f.match(134, [("태그로 읽음", "li.[[innerHTML]] = 댓글", "코드가 돎", "bad"), ("글자로 읽음", "li.[[textContent]] = 댓글", "글자로 보임", "good")], ("브라우저는", "화면에 넣는 코드", "결과"), (124, 390, 100))
f.done()

O, X = ("됨", "bad"), ("막힘", "good")
f = Net("14-08", "방어마다", "겹마다 막는 것이 달라요", 0, "HttpOnly는 쿠키 훔치기만 막아요. CSP의 connect-src는 fetch로 내보내기를, nonce는 코드가 도는 것 자체를 막아요")
f.grid(82, [("댓글의 코드 실행", (O, O, X)), ("로그인 쿠키 읽기", (X, O, X)), ("내 정보 요청하기", (O, O, X)), ("fetch로 내보내기", (O, X, X))], ("HttpOnly", "connect-src", "nonce"), 190, 506)
f.done()

f = Net("14-08", "난수", "난수를 아는 코드만 돌아요", 0, "서버가 답마다 새 난수를 헤더에 적고, 우리 스크립트에도 같은 값을 넣어요. 댓글에 섞인 코드는 난수가 없어서 막혀요")
f.box(24, 72, 672, 34, "", tone="plan"); f.code(38, 94, "Content-Security-Policy: script-src 'nonce-[[aca4418d…]]'", "plan")
f.match(134, [("우리 코드", "<script nonce=\"[[aca4418d…]]\">", "돎", "good"), ("댓글의 코드", "<img src=x onerror=\"…\">", "막힘", "bad")], ("누구의 것", "화면에 든 것", "결과"), (124, 410, 80))
f.done()

f = Net("14-08", "합친_그림", "댓글 하나가 지나는 겹", 0, "저장할 때는 그대로 두고, 화면에 넣을 때 글자로 바꿔요. 놓친 것은 CSP가 막고 서버에 알려요. 그래도 뚫리면 HttpOnly가 쿠키만은 지켜요")
for x, a, b, t in ((24, "저장", "원래 글 그대로", "plain"), (200, "출력", "글자로 바꿈", "good"), (376, "CSP", "놓친 코드를 막음", "plan"), (552, "HttpOnly", "쿠키만은 지킴", "main")):
    f.box(x, 74, 144, 64, a, sub=b, tone=t, size=16)
    if x < 552: f.arrow(x + 147, 106, x + 173, 106, "", tone="rest")
f.arrow(448, 142, 448, 168, "", tone="plan"); f.text(448, 188, "/report로 알림", 14, "plan", True, "middle")
f.done()
