from anim import Scene

S = Scene(
    "외래 키는 주인 쪽 화살표만 따라가는 과정",
    "객체에는 품목에서 주문으로, 주문에서 품목으로 가는 두 참조가 있지만 테이블에는 외래 키 하나뿐이다. 외래 키가 있는 쪽인 품목의 order 필드가 주인이다. "
    "거울인 items에만 넣으면 외래 키는 비어 있고, 주인을 바꿔야 값이 들어간다.",
    [(3.0, "① 객체엔 화살표가 두 개, 표에는 외래 키가 하나뿐이에요"),
     (3.0, "② 외래 키가 있는 표의 쪽, OrderItem.order가 주인이에요"),
     (3.0, "③ 반대쪽은 거울: mappedBy = \"order\". 읽기만 해요"),
     (4.2, "④ 거울에만 넣으면 외래 키는 null! 주인을 바꿔야 들어가요"),
     (3.4, "⑤ order.items는 DB를 읽어 채워요. 그래서 DB가 기준이에요")],
    h=500, head="외래 키의 주인은 한 명")

S.text(24, 88, "자바 객체", 13, "aux", "start", True)
S.box(60, 104, 220, 84, "CafeOrder 7", "List<OrderItem> items", "ink", size=16)
S.box(520, 104, 220, 84, "OrderItem 라떼", "CafeOrder order", "ink", size=16)
S.box(520, 104, 220, 84, "OrderItem 라떼", "CafeOrder order  👑", "ok", on=(2, 5), size=16)
S.box(60, 104, 220, 84, "CafeOrder 7", "items  (거울)", "aux", on=(3, 5), size=16)
S.arrow(520, 128, 280, 128, "ok", "order", dy=-10)
S.arrow(280, 168, 520, 168, "flow", on=(1, 2))
S.arrow(280, 168, 520, 168, "aux", on=(3, 5), dash=True)
S.text(400, 188, "items", 13, "flow", on=(1, 2)); S.text(400, 188, "items (mappedBy)", 13, "aux", on=(3, 5))
S.line(24, 236, 776, 236, "aux", dash=True)
S.text(24, 262, "데이터베이스 표", 13, "aux", "start", True)
S.box(60, 278, 220, 60, "orders", "id = 7", "ink", size=15)
S.box(470, 278, 160, 60, "order_item", "라떼 1잔", "ink", size=15)
S.box(630, 278, 130, 60, "order_id", "외래 키", "flow", on=(1, 3), size=15)
S.box(630, 278, 130, 60, "null", "order_id", "bad", on=(4, 4), size=16)
S.box(630, 278, 130, 60, "7", "order_id", "ok", on=(5, 5), size=16)
S.arrow(470, 320, 280, 320, "aux", "order_id → orders.id", dy=20)
S.box(60, 366, 330, 46, "order.items.add(item)", None, "bad", on=(4, 4), size=14, mono=True)
S.box(430, 366, 330, 46, "item.order = order", None, "ok", on=(4, 5), size=14, mono=True)
S.box(60, 366, 330, 46, "select … where order_id = 7", None, "flow", on=(5, 5), size=14, mono=True)
S.dot([(695, 188), (695, 278)], 1, "flow", "이 열 하나", start=0.2, end=0.8)
S.dot([(695, 278), (660, 170)], 2, "ok", "여기가 주인", start=0.15, end=0.75)
S.dot([(520, 146), (280, 146)], 3, "aux", "비춰 줄게요", start=0.15, end=0.75)
S.dot([(170, 188), (400, 215), (680, 278)], 4, "bad", "반영 안 됨", start=0.02, end=0.4)
S.dot([(660, 188), (695, 278)], 4, "ok", "order_id = 7", start=0.55, end=0.92)
S.dot([(470, 300), (170, 188)], 5, "ok", "라떼", start=0.15, end=0.75)
