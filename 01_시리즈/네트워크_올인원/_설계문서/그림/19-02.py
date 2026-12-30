"""19-02 Server-Sent Events. 값은 _examples/19-02 실습에서 2026-12-24에 본 것이에요(Spring Boot 4.2.1, nginx 1.29.8, 크롬은 Playwright 1.66.1)."""
from netfig import Net

f = Net("19-02", "대표", "한 번 물으면 답이 끝나지 않아요", 350, "손님이 GET /stream을 한 번 보내면 서버는 답을 끝내지 않고, 주문 접수, 배달원 배정, 도착 소식을 생길 때마다 이어서 보내요")
f.lanes("브라우저", "앱", 62, 330, 3.0, xl=200, xr=520)
f.send(2, 9, "GET /stream", "main")
for t, what in ((18, "주문 접수"), (38, "배달원 배정"), (64, "도착")): f.send(t, 9, what, "good", back=True)
f.done()

f = Net("19-02", "글자", "소식 하나의 실제 글자", 0, "id 줄은 번호, event 줄은 종류, data 줄은 내용이고 빈 줄이 소식의 끝이에요. 콜론으로 시작하는 줄은 무시돼요")
f.match(70, [("번호", "id:1", "끊기면 여기부터", "main"), ("종류", "event:order", "받을 함수 고르기", "plan"), ("내용", "data: accepted", "글자만 돼요", "good"),
             ("끝", "", "이때 배달돼요", "rest"), ("주석", ":beat", "버려져요", "rest")], heads=("역할", "보낸 줄", "브라우저"), widths=(110, 330, 200))
f.done()

f = Net("19-02", "다시_붙기", "끊긴 사이에 소식 둘이 생기면", 420, "1번을 받은 뒤 연결이 끊겨요. 그 사이 2번과 3번이 생기고, 브라우저가 1초 뒤 Last-Event-ID 1을 붙여 다시 물으면 앱이 2번과 3번을 보내요")
f.lanes("브라우저", "앱", 62, 400, 3.0, xl=200, xr=480)
f.send(2, 8, "GET /stream", "main"); f.send(16, 8, "1번 접수", "good", back=True)
f.mark(32, "연결 끊김", "right", "bad", True); f.mark(43, "2번, 3번이 생김", "right", "rest")
f.hold(34, 62, "1초 쉼", "left", "rest")
f.send(62, 9, "Last-Event-ID: 1", "main"); f.send(77, 8, "2번 배정", "good", back=True); f.send(87, 8, "3번 도착", "good", back=True)
f.done()

f = Net("19-02", "포기", "앱이 5초에 죽고 12초에 살아나면", 0, "앱에 직접 붙은 브라우저는 되풀이하다 12초에 다시 붙어요. nginx를 거친 브라우저는 502를 받고 영영 포기해요. 직접 다시 여는 코드를 넣으면 18초에 붙어요")
f.spans(76, [("앱에 직접", [(0, 5, "붙음", "good"), (5, 12, "되풀이", "wait"), (12, 24, "붙음", "good")]), ("nginx를 거쳐", [(0, 5, "붙음", "good"), (5, 24, "502를 받고 포기", "bad")]),
             ("다시 여는 코드", [(0, 5, "붙음", "good"), (5, 18, "되풀이", "wait"), (18, 24, "붙음", "good")])], 24, ticks=(0, 5, 12, 18), unit="초")
f.done()

f = Net("19-02", "모으는_프록시", "1초마다 보낸 소식 다섯이 5초 동안", 0, "nginx의 기본값에서는 다섯이 제때 닿고, HTTP/1.0으로 앱을 부르거나 압축을 켜면 하나도 안 닿고, 버퍼를 끄면 제때 닿아요")
f.match(70, [("지금의 기본값", "proxy_pass http://127.0.0.1:8080;", "5개, 제때", "good"), ("옛 기본값", "proxy_http_version [[1.0]];", "0개", "bad"), ("압축", "[[gzip_types]] text/event-stream;", "0개", "bad"),
             ("버퍼 끄기", "proxy_buffering [[off]];", "5개, 제때", "good")], heads=("nginx", "설정", "닿은 것"), widths=(140, 350, 150))
f.done()

f = Net("19-02", "여섯", "같은 서버에 SSE 여섯을 열어 두고 /hello를 부르면", 0, "HTTP/1.1에서는 연결 여섯이 다 차서 /hello가 기다리고, HTTP/2에서는 연결 하나를 나눠 써서 7ms 만에 답이 와요")
six = [("SSE", "main")] * 6
f.grid(66, [("HTTP/1.1", six + [("대기", "bad")]), ("HTTP/2", six + [("7ms", "good")])], heads=("", "", "", "", "", "", "/hello"), x=130, w=540, size=14)
f.done()
