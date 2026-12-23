from anim import Scene

S = Scene(
    "한 번 보낸 메시지가 구독자 모두에게 퍼지는 과정",
    "전광판, 손님, 바리스타가 WebSocket으로 접속해 연결을 열어 둔다. 전광판과 손님이 주문 토픽을 구독하면 브로커가 명단에 적는다. "
    "바리스타가 보낸 메시지는 컨트롤러를 거쳐 브로커로 가고, 브로커가 구독자마다 한 장씩 내보낸다.",
    [(3.0, "① Upgrade: websocket → 101. 연결이 열린 채로 남아요"),
     (2.8, "② STOMP CONNECT: 저는 누구예요 → CONNECTED"),
     (3.4, "③ 전광판과 손님이 /topic/orders를 구독해요. 명단에 적혀요"),
     (3.0, "④ 바리스타가 /app으로 보내요. 그래서 컨트롤러가 받아요"),
     (3.0, "⑤ 컨트롤러의 반환값이 브로커로 들어가요"),
     (3.6, "⑥ 브로커가 명단을 보고 구독자마다 한 장씩 보내요")],
    h=480, head="한 번 보내면 모두에게")

for y, n, s, last in [(90, "전광판", "화면", "7번 제조 중"), (196, "손님 taein", "휴대폰", "7번 제조 중"), (316, "바리스타", "태블릿", None)]:
    S.box(24, y, 130, 66, n, s, "ink", size=14)
    if last:
        S.box(24, y, 130, 66, n, last, "ok", on=(6, 6), size=14)
    S.line(154, y + 33, 236, y + 33, "aux", on=None, dash=True)
    S.line(154, y + 33, 236, y + 33, "ok", on=(1, 6))
S.panel(236, 70, 540, 344, "스프링 서버")
S.box(256, 110, 120, 270, "들어오고\n나가는 문", "/ws", "flow", size=14)
S.box(440, 300, 150, 80, "컨트롤러", "@MessageMapping", "aux", size=14)
S.box(440, 300, 150, 80, "컨트롤러", "상태를 바꿔요", "ok", on=(4, 5), size=14)
S.box(440, 110, 150, 120, "브로커", "/topic · /queue", "aux", size=15)
S.box(440, 110, 150, 120, "브로커", "/topic · /queue", "warn", on=(3, 3), size=15)
S.box(440, 110, 150, 120, "브로커", "/topic · /queue", "ok", on=(5, 6), size=15)
S.panel(622, 104, 138, 132, "/topic/orders 명단")
S.text(691, 180, "비어 있음", 13, "aux", on=(1, 2))
S.box(634, 140, 114, 34, "전광판", None, "ok", on=(3, 6), size=13)
S.box(634, 186, 114, 34, "taein", None, "ok", on=(3, 6), size=13)
for y in (123, 229, 349):
    S.dot([(154, y), (256, y)], 1, "flow", "Upgrade", start=0.05, end=0.45)
    S.dot([(256, y), (154, y)], 1, "ok", "101", start=0.55, end=0.9)
    S.dot([(154, y), (256, y)], 2, "flow", "CONNECT", start=0.05, end=0.45)
    S.dot([(256, y), (154, y)], 2, "ok", "CONNECTED", start=0.55, end=0.9)
S.dot([(154, 123), (440, 150)], 3, "warn", "구독", start=0.05, end=0.4)
S.dot([(154, 229), (440, 190)], 3, "warn", "구독", start=0.4, end=0.75)
S.dot([(154, 349), (440, 340)], 4, "flow", "/app/orders/7/status", start=0.05, end=0.7)
S.dot([(515, 300), (515, 230)], 5, "ok", "7번 제조 중", start=0.1, end=0.75)
S.dot([(440, 150), (154, 123)], 6, "ok", "7번 제조 중", start=0.1, end=0.65)
S.dot([(440, 190), (154, 229)], 6, "ok", "7번 제조 중", start=0.1, end=0.65)
