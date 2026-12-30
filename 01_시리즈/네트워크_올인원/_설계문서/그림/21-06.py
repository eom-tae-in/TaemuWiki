"""21-06 Webhook. 값은 _examples/21-06(Spring Boot 4.2.1, JDK 25의 Pay.java)에서 2026-12-24에 본 것이에요."""
from netfig import Net

f = Net("21-06", "대표", "알림 네 통을 받았을 때", 0, "처음 온 알림은 장부에 적고 204, 또 온 알림은 이미 있으니 적지 않고 204, 금액을 고친 것과 10분 전 것은 서명 확인에서 걸려 401이에요")
f.grid(76, [("처음 온 것", [("맞음", "good"), ("적음", "good"), ("204", "good")]), ("또 온 것", [("맞음", "good"), ("이미 있음", "rest"), ("204", "good")]),
            ("금액을 고친 것", [("서명이 다름", "bad"), ("", "plain"), ("401", "bad")]), ("10분 전 것", [("시각이 어긋남", "bad"), ("", "plain"), ("401", "bad")])],
       heads=("서명 확인", "장부", "답"), x=150, w=540)
f.done()

f = Net("21-06", "서명", "서명이 지키는 것", 220, "알림 번호, 보낸 시각, 본문을 점으로 이은 글과 비밀 값을 HMAC-SHA256에 넣으면 서명이 나와요. 어느 하나가 바뀌면 서명이 달라져요")
f.box(24, 66, 118, 50, "msg_31_1", tone="main", size=15)
f.box(154, 66, 136, 50, "1798122413", tone="main", size=15)
f.box(302, 66, 394, 50, '{"type":"payment.paid", …}', tone="main", size=15)
f.text(83, 136, "번호", size=14, anchor="middle"); f.text(222, 136, "보낸 시각", size=14, anchor="middle"); f.text(499, 136, "본문", size=14, anchor="middle")
f.box(24, 156, 180, 46, "비밀 값", tone="shared", size=15)
f.box(250, 156, 170, 46, "HMAC-SHA256", tone="plan", size=15)
f.box(466, 156, 230, 46, "v1,…", "webhook-signature", tone="good", size=15)
f.arrow(204, 179, 250, 179); f.arrow(420, 179, 466, 179); f.arrow(335, 118, 335, 156)
f.done()

f = Net("21-06", "늦은_답", "3초 일하고 답하면, 한 번 낸 돈에 적립 네 번", 0, "보내는 쪽은 2초를 기다리다 포기하고 1초, 2초, 4초 뒤에 다시 보내요. 받는 쪽은 매번 3초 동안 끝까지 일해서 적립이 400점이 돼요")
f.spans(76, [("결제 회사", [(0, 2, "포기", "bad"), (3, 5, "포기", "bad"), (7, 9, "포기", "bad"), (13, 15, "포기", "bad")]),
             ("우리 서버", [(0, 3, "+100", "shared"), (3, 6, "+100", "shared"), (7, 10, "+100", "shared"), (13, 16, "+100", "shared")])], 16, x=110, w=570, ticks=(0, 3, 7, 13, 16), unit="초")
f.done()

f = Net("21-06", "순서", "먼저 낸 것이 나중에 와요", 330, "결제 알림의 첫 시도가 사라지고, 환불 알림이 0.6초에 먼저 도착해요. 다시 보낸 결제 알림은 1.1초에 도착해요")
f.lanes("결제 회사", "우리 서버", 66, 306, 160, start=-0.05)
f.send(0.0, 0.1, "paid", lost=True)
f.send(0.45, 0.12, "refunded", tone="good")
f.send(1.0, 0.12, "paid, 다시", tone="shared")
f.mark(0.57, "환불", side="right", tone="good", bold=True)
f.mark(1.12, "결제 완료?", side="right", tone="bad", bold=True)
f.done()
