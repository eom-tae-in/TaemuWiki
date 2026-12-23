from anim import Scene

S = Scene(
    "인터페이스 메서드 호출이 HTTP 요청으로 번역되는 과정",
    "paymentClient.approve 호출을 프록시가 가로챈다. approve 담당 번역기가 애노테이션으로 요청서의 틀을 잡고 인자를 헤더와 본문 칸에 채운다. "
    "완성된 요청서를 어댑터가 RestClient로 보내고, 응답을 반환 타입으로 바꿔 돌려준다.",
    [(3.0, "① 주입받은 건 프록시예요. 호출을 가로채요"),
     (2.6, "② approve 메서드를 맡은 번역기를 꺼내요"),
     (3.0, "③ 애노테이션으로 요청서의 틀을 채워요"),
     (3.2, "④ 인자를 제 칸에 넣어요. 본문은 본문에, 키는 헤더에"),
     (2.4, "⑤ 요청서 완성! HttpRequestValues"),
     (3.2, "⑥ 어댑터가 RestClient로 진짜 요청을 보내요"),
     (3.4, "⑦ 응답을 반환 타입 ResponseEntity<Payment>로 바꿔 돌려줘요")],
    h=500, head="호출이 요청으로 번역돼요")

S.box(24, 74, 300, 72, "paymentClient.approve(", "new ApproveRequest(…), \"idem-order-1\")", "ink", size=14, mono=True)
S.box(24, 178, 140, 62, "$Proxy65", "JDK 동적 프록시", "aux", size=14)
S.box(24, 178, 140, 62, "$Proxy65", "잠깐, 제가 받아요", "warn", on=(1, 1), size=14)
S.panel(184, 166, 140, 200, "번역기 서랍")
for y, n in [(198, "approve"), (250, "cancel"), (302, "find")]:
    S.box(198, y, 112, 42, n, None, "aux", size=13)
S.box(198, 198, 112, 42, "approve", None, "ok", on=(2, 5), size=13)
S.panel(350, 74, 270, 292, "요청서 (HttpRequestValues)")
F = [(106, "주소", "POST /v1/payments", 3), (166, "Accept", "application/json", 3), (226, "Idempotency-Key", "idem-order-1", 4), (286, "본문", "{ order-1, 4500 }", 4)]
for y, a, b, n in F:
    S.box(364, y, 242, 50, a, "비어 있음", "aux", on=(1, n - 1), size=13, dash=True)
    S.box(364, y, 242, 50, a, b, "flow" if n == 3 else "warn", on=(n, 4), size=13)
    S.box(364, y, 242, 50, a, b, "ok", on=(5, 7), size=13)
S.box(644, 106, 132, 72, "RestClient\nAdapter", None, "aux", size=14)
S.box(644, 106, 132, 72, "RestClient\nAdapter", None, "ok", on=(6, 7), size=14)
S.box(644, 206, 132, 62, "RestClient", "base-url · 타임아웃", "aux", size=14)
S.box(644, 206, 132, 62, "RestClient", "base-url · 타임아웃", "ok", on=(6, 7), size=14)
S.box(644, 304, 132, 62, "결제 서버", None, "ink", size=14)
S.arrow(710, 178, 710, 206, "aux"); S.arrow(710, 268, 710, 304, "aux")
S.box(24, 376, 300, 48, "ResponseEntity<Payment>", "상태 · 헤더 · 본문", "ok", on=(7, 7), size=13, mono=True)
S.dot([(94, 146), (94, 190)], 1, "flow", "approve()", start=0.15, end=0.75)
S.dot([(164, 209), (210, 219)], 2, "flow", "approve", start=0.1, end=0.7)
S.dot([(310, 219), (380, 131)], 3, "flow", "@PostExchange", start=0.05, end=0.5)
S.dot([(310, 219), (380, 191)], 3, "flow", "accept", start=0.45, end=0.85)
S.dot([(270, 134), (400, 251)], 4, "warn", "@RequestHeader", start=0.05, end=0.5)
S.dot([(150, 134), (400, 311)], 4, "warn", "@RequestBody", start=0.45, end=0.9)
S.dot([(606, 140), (644, 140)], 6, "flow", "요청서", start=0.0, end=0.3)
S.dot([(710, 178), (710, 316)], 6, "flow", "POST", start=0.4, end=0.85)
S.dot([(644, 335), (484, 386), (324, 400)], 7, "ok", "200 승인", start=0.05, end=0.7)
