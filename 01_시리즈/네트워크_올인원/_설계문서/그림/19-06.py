"""19-06 STOMP와 SockJS. 값은 _examples/19-06 실습에서 2026-12-24에 본 것이에요(Spring Boot 4.2.1, stompjs 7.5.0, sockjs-client 1.6.1, nginx 1.29.8, 크롬 161)."""
from netfig import Net

f = Net("19-06", "대표", "주소가 적힌 메시지는 그 방에만 가요", 300, "mina가 7번 방으로 보낸 말을 앱이 받아 7번 방을 구독한 사람에게만 전해요. 8번 방을 구독한 jun에게는 가지 않아요")
f.box(24, 128, 120, 60, "mina", tone="main", size=16)
f.panel(270, 72, 190, 200, "앱"); f.box(286, 112, 158, 56, "7번 방", tone="good", size=16); f.box(286, 196, 158, 56, "8번 방", tone="rest", size=16)
f.arrow(144, 148, 284, 148, "/app/rooms/7", "main")
f.box(576, 112, 120, 56, "mina, boss", tone="good", size=15); f.box(576, 196, 120, 56, "jun", tone="rest", size=15)
f.arrow(444, 140, 574, 140, "\"hi\"", "good"); f.line(444, 224, 576, 224, "rest", dashed=True); f.text(510, 216, "안 감", 13, "rest", anchor="middle")
f.done()

f = Net("19-06", "프레임", "WebSocket 메시지 안의 STOMP 프레임", 0, "첫 줄은 할 일, 다음 줄들은 이름과 값, 빈 줄 뒤가 내용이고 0바이트 하나로 끝나요")
f.match(70, [("할 일", "[[SEND]]", "보내기", "main"), ("헤더", "destination:[[/app/rooms/7]]", "받을 곳", "plan"), ("빈 줄", " ", "헤더의 끝", "rest"), ("내용", "[[hi]]", "앱이 정한 모양", "good")],
        heads=("자리", "보낸 글자 그대로", "뜻"), widths=(110, 370, 160))
f.done()

f = Net("19-06", "구독", "구독한 번호가 답장에 붙어 와요", 366, "손님이 연결과 구독을 하고 글을 보내면, 앱은 구독할 때 정한 번호를 붙여 메시지를 보내요")
f.lanes("브라우저", "앱", 62, 350, 3.0, xl=170, xr=530)
f.send(2, 7, "CONNECT, 토큰", "main"); f.send(13, 7, "CONNECTED", "shared", back=True)
f.send(28, 7, "SUBSCRIBE, id:s1", "plan"); f.send(48, 7, "SEND hi", "main"); f.send(62, 7, "MESSAGE, subscription:s1", "good", back=True)
f.done()

f = Net("19-06", "순서", "1부터 차례로 보냈는데 받은 순서는", 0, "앱이 1부터 차례로 1,000개를 보냈는데 손님은 2, 5, 7, 3, 6, 8 순서로 받은 곳이 있었어요. 순서를 지키는 설정을 켜면 차례로 와요")
f.grid(76, [("기본값", [(str(n), "bad" if n in (3, 6) else "rest") for n in (2, 5, 7, 3, 6, 8)]), ("순서 지키기", [(str(n), "good") for n in (3, 4, 5, 6, 7, 8)])], heads=("",) * 6, x=160, w=520)
f.done()

f = Net("19-06", "SockJS", "WebSocket이 막힌 길에서 SockJS가 하는 일", 426, "먼저 물어보고, WebSocket을 해 보고 거절당하면, 끝나지 않는 응답 하나로 받고 보낼 때마다 POST를 새로 보내요")
f.lanes("브라우저", "nginx와 앱", 62, 410, 3.0, xl=190, xr=530)
f.send(2, 6, "GET /sock/info", "rest"); f.send(14, 6, "WebSocket", "main"); f.send(24, 6, "400", "bad", back=True)
f.send(40, 6, "POST xhr_streaming", "shared"); f.send(52, 6, "소식", "good", back=True); f.send(66, 6, "POST xhr_send", "main"); f.send(78, 6, "소식", "good", back=True); f.send(92, 6, "POST xhr_send", "main")
f.done()
