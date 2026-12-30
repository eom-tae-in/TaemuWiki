"""14-06 CORS. 값은 _examples/14-06 실습에서 2026-12-24에 본 것이에요(Chrome 161, Spring Boot 4.2.1, nginx 1.29.8, 시간은 왕복 50ms)."""
from netfig import Net

f = Net("14-06", "대표", "서버의 허락 한 줄이 있어야 답을 읽어요", 0, "https://www.example.com의 화면이 https://api.example.com을 불러요. 답에 그 화면의 출처를 적은 Access-Control-Allow-Origin이 있으면 읽고, 없으면 200이어도 막혀요")
f.match(72, [("허락이 있음", "Access-Control-Allow-Origin: [[https://www.example.com]]", "읽음", "good"), ("허락이 없음", "HTTP/2 200", "막힘", "bad")], ("API의 답", "답에 든 것", "화면은"), (112, 434, 68))
f.done()

f = Net("14-06", "먼저_묻기", "DELETE는 물어보고 나서 보내요", 0, "브라우저가 먼저 OPTIONS로 www.example.com의 화면이 DELETE를 보내도 되는지 물어요. 서버가 허락하면 그때 진짜 DELETE를 보내요")
f.lanes("브라우저", "API", 66, 318, 1.7)
f.send(6, 22, "OPTIONS, DELETE를 보내도 되나요?", "plan")
f.send(32, 22, "되는 메서드: GET, POST, PUT, DELETE", "good", back=True)
f.send(64, 22, "DELETE /open/bikes", "main")
f.send(90, 22, "200", "good", back=True)
f.done()

f = Net("14-06", "가르는_기준", "폼으로 만들 수 있으면 바로 가요", 0, "GET과 폼 모양의 POST는 묻지 않고 바로 가요. JSON을 담은 POST, DELETE, Authorization을 붙인 GET은 먼저 물어요")
f.match(72, [("GET", "fetch(url)", "바로", "good"), ("폼 POST", "Content-Type: application/x-www-form-urlencoded", "바로", "good"), ("JSON POST", "Content-Type: [[application/json]]", "먼저 물음", "plan"), ("로그인 헤더", "[[Authorization]]: Bearer …", "먼저 물음", "plan"), ("DELETE", "method: '[[DELETE]]'", "먼저 물음", "plan")], ("요청", "보이는 모양", "보내기 전에"), (112, 400, 102))
f.done()

f = Net("14-06", "묻는_값", "묻는 왕복은 기억해 두면 사라져요", 0, "왕복 50ms에서 같은 PUT을 두 번 보냈어요. 처음에는 묻는 왕복이 더해져 119ms, 다음에는 60ms예요")
f.spans(84, [("첫 PUT", [(0, 59, "먼저 묻기", "plan"), (59, 119, "PUT", "main")]), ("다음 PUT", [(0, 60, "PUT 60ms", "main")])], 130, ticks=(0, 60, 119))
f.done()

f = Net("14-06", "합친_그림", "막혔을 때 보는 차례", 0, "콘솔에 preflight가 적혀 있으면 OPTIONS의 답부터 봐요. 아니면 서버의 상태 코드를 봐요. 500이나 502면 CORS가 아니라 서버의 오류예요. 200이면 허락하는 헤더를 봐요")
f.box(24, 72, 210, 62, "콘솔의 글", sub="blocked by CORS policy", tone="now", size=16)
for y, a, b, t in ((72, "preflight가 적힘", "OPTIONS의 답: 401, 403, 빠진 메서드", "plan"), (148, "상태가 500, 502", "서버의 오류부터", "bad"), (224, "상태가 200", "출처의 허락: 없음, 둘, 별표와 쿠키", "main")):
    f.box(300, y, 396, 62, a, sub=b, tone=t, size=16)
    f.line(267, 103, 267, y + 31, tone="rest") if y > 72 else f.line(236, 103, 267, 103, tone="rest"); f.arrow(267, y + 31, 296, y + 31, "", tone="rest")
f.done()
