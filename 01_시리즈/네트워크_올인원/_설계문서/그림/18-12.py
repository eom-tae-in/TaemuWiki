"""18-12 요청이 Controller에 도달하기까지. 값은 _examples/18-12 실습에서 2026-12-24에 본 것이에요(Spring Boot 4.2.1, Tomcat 11.0.30, 커널 6.18)."""
from netfig import Net

f = Net("18-12", "대표", "못 지나간 요청은 그 자리에서 답을 받고 돌아가요", 0, "요청은 커널, Tomcat, 필터, DispatcherServlet, 값 채우기, Controller 순서로 지나고, 자리마다 돌려보내는 답이 달라요")
rows = [("커널", "연결 거부, 시간 초과", "bad"), ("Tomcat", "400 (HTML)", "bad"), ("필터", "401, 403", "shared"), ("DispatcherServlet", "404, 405", "shared"),
        ("값 채우기", "400 (JSON), 415", "shared"), ("Controller", "200, 500", "good")]
for i, (name, out, tone) in enumerate(rows):
    y = 70 + i * 54
    f.box(60, y, 220, 38, name, tone="main" if i < 5 else "good", size=16)
    if i < 5: f.arrow(170, y + 39, 170, y + 53, "", tone="rest")
    f.arrow(284, y + 19, 416, y + 19, "", tone=tone)
    f.box(420, y, 236, 38, out, tone=tone, size=15)
f.done()

f = Net("18-12", "시간", "GET /bikes/123, 같은 컴퓨터에서 80µs쯤", 0, "보내서 필터까지 44µs, 필터에서 인터셉터까지 3.3µs, 인터셉터에서 Controller까지 1.8µs, Controller에서 답을 받기까지 31.5µs예요")
f.bars(72, [("커널과 Tomcat", 44.0, "44.0µs", "main"), ("DispatcherServlet", 3.3, "3.3µs", "plan"), ("값 채우기", 1.8, "1.8µs", "plan"), ("JSON과 돌아가기", 31.5, "31.5µs", "main")], 44, x=170, w=420)
f.done()

f = Net("18-12", "첫_요청", "켠 직후의 요청과 익은 뒤의 요청", 0, "켠 뒤 첫 요청은 132ms, 둘째는 4.1ms, 셋째는 3.3ms, 4만 번 뒤에는 0.08ms예요")
f.bars(72, [("첫째", 132.3, "132.3ms", "bad"), ("둘째", 4.1, "4.1ms", "shared"), ("셋째", 3.3, "3.3ms", "shared"), ("4만 번 뒤", 0.08, "0.08ms", "good")], 132.3, x=120, w=450)
f.done()

f = Net("18-12", "답의_모양", "같은 400, 다른 답", 0, "Tomcat이 돌려보낸 400은 HTML이고 필터의 로그에 없어요. 스프링이 돌려보낸 400은 JSON이고 필터의 로그에 있어요")
f.match(70, [("Tomcat", "[[<!doctype html>]]…HTTP Status 400", "필터 로그\n없음", "bad"), ("스프링", '[["status":400]],"error":"Bad Request"…', "필터 로그\n있음", "shared")], heads=("보낸 이", "답의 본문", "흔적"), widths=(100, 400, 130))
f.done()
