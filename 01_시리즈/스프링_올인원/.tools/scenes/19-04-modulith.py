from anim import Scene

S = Scene(
    "Spring Modulith: 모듈 경계를 넘는 직접 호출은 막히고, 소식만 건너간다",
    "주문 모듈과 재고 모듈이 나란히 있다. 재고가 주문의 안쪽 클래스를 직접 쓰면 검사가 막는다. "
    "주문이 끝나면 사건을 발행하고 기록장에 적은 뒤 커밋한다. 재고는 커밋 뒤에 따로 처리하고 완료로 바꾼다. 실패하면 기록이 남아 다시 보낸다.",
    [(3.0, "① 재고가 주문의 안쪽 클래스를 쓰면 verify() 테스트가 실패해요"),
     (2.8, "② 대신 주문이 '주문 끝났어요'라는 사건을 내보내요"),
     (2.8, "③ 받을 사람과 내용을 기록장에 적고, 주문과 함께 커밋해요"),
     (2.8, "④ 커밋 뒤에 다른 스레드가 재고를 줄이고, 완료로 표시해요"),
     (3.0, "⑤ 재고가 실패해도 주문은 무사해요. 기록이 실패로 남아요"),
     (3.0, "⑥ 고친 뒤 다시 보내면 그 자리부터 이어져요")],
    h=470, head="부르지 말고, 알려 주세요")

S.panel(24, 62, 290, 200, "주문 모듈")
S.panel(486, 62, 290, 200, "재고 모듈")
S.box(44, 100, 118, 64, "Ordering", "공개", "flow", size=15)
S.box(178, 100, 118, 64, "OrderCompleted", "공개 사건", "ok", size=13)
S.box(44, 182, 252, 60, "internal", "OrderRow · OrderRepository", "aux", dash=True, size=14)
S.box(550, 124, 160, 72, "Inventory", "리스너", "flow", on=(1, 3), size=16)
S.box(550, 124, 160, 72, "Inventory", "원두 줄이는 중", "ok", on=(4, 4), size=16)
S.box(550, 124, 160, 72, "Inventory", "점검 중!", "bad", on=(5, 5), size=16)
S.box(550, 124, 160, 72, "Inventory", "원두 줄이는 중", "ok", on=(6, 6), size=16)

S.arrow(550, 176, 300, 212, "bad", on=(1, 1), dash=True)
S.text(425, 176, "✕", 34, "bad", bold=True, on=(1, 1))
S.text(400, 236, "안쪽 타입은 못 써요", 14, "bad", bold=True, on=(1, 1))

S.panel(200, 290, 400, 112, "발행 기록장 (event_publication)")
S.box(222, 324, 356, 58, "비어 있음", "", "aux", on=(1, 2), dash=True)
S.box(222, 324, 356, 58, "OrderCompleted → Inventory", "PUBLISHED · 주문과 함께 커밋", "warn", on=(3, 3), size=15)
S.box(222, 324, 356, 58, "OrderCompleted → Inventory", "COMPLETED", "ok", on=(4, 4), size=15)
S.box(222, 324, 356, 58, "OrderCompleted → Inventory", "FAILED · 1번 시도", "bad", on=(5, 5), size=15)
S.box(222, 324, 356, 58, "OrderCompleted → Inventory", "COMPLETED · 2번 시도", "ok", on=(6, 6), size=15)

S.dot([(162, 132), (237, 100), (400, 100)], 2, "ok", "주문 끝!", start=0.05, end=0.8)
S.dot([(237, 164), (400, 322)], 3, "warn", "적기", start=0.08, end=0.7)
S.dot([(296, 132), (550, 150)], 4, "ok", "주문 끝!", start=0.02, end=0.4)
S.dot([(630, 196), (578, 345)], 4, "ok", "완료", start=0.55, end=0.92)
S.dot([(296, 132), (550, 150)], 5, "ok", "주문 끝!", start=0.02, end=0.4)
S.dot([(630, 196), (578, 345)], 5, "bad", "실패", start=0.55, end=0.92)
S.dot([(520, 324), (590, 198)], 6, "ok", "다시", start=0.02, end=0.4)
S.dot([(630, 196), (578, 345)], 6, "ok", "완료", start=0.55, end=0.92)
