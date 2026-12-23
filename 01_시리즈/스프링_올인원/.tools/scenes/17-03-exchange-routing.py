from anim import Scene

S = Scene(
    "익스체인지 라우팅: 메시지가 라우팅 키에 따라 여러 큐로 갈라지는 장면",
    "보내는 쪽은 큐를 모르고 토픽 익스체인지 cafe.orders에 라우팅 키와 함께 보낸다. 익스체인지는 바인딩 패턴과 비교해 "
    "맞는 큐마다 한 부씩 넣는다. order.gangnam.placed는 세 큐 모두로, order.busan.placed는 주방과 통계로, "
    "order.gangnam.cancelled는 통계와 강남으로 가고, 맞는 곳이 없는 menu.changed는 버려진다.",
    [(2.4, "① 큐는 패턴으로 익스체인지에 묶여 있어요. 보내는 쪽은 큐를 몰라요"),
     (2.8, "② order.gangnam.placed — 세 패턴에 모두 맞아 세 큐에 한 부씩"),
     (2.8, "③ order.busan.placed — 강남 큐의 패턴에는 안 맞아요"),
     (2.8, "④ order.gangnam.cancelled — placed만 받는 주방에는 안 가요"),
     (2.8, "⑤ menu.changed — 맞는 큐가 없으면 조용히 버려져요")],
    h=470, head="보낼 때는 큐 이름이 아니라 라우팅 키를 적어요")

S.box(24, 196, 130, 70, "주문 서비스", "보내는 쪽", "flow")
S.box(246, 176, 160, 110, "cafe.orders", "토픽 익스체인지", "warn", size=17)
S.arrow(156, 231, 244, 231, "flow")
rows = [(84, "kitchen (주방)", "order.*.placed"), (200, "stats (통계)", "order.#"), (316, "gangnam (강남)", "order.gangnam.*")]
for y, name, pat in rows:
    S.box(580, y, 190, 66, name, pat, "ok", size=16)
    S.line(408, 231, 578, y + 33, "ink")
A, B = (156, 231), (326, 231)
def go(step, label, ys, color="flow"):
    for y in ys:
        S.dot([A, B, (408, 231), (520, y + 33 + (231 - y - 33) * 0.34)], step, color, label, start=0.08, end=0.75)
go(2, "gangnam.placed", [84, 200, 316])
go(3, "busan.placed", [84, 200])
go(4, "gangnam.cancelled", [200, 316], "warn")
S.dot([A, B, (326, 372)], 5, "bad", "menu.changed", start=0.08, end=0.7)
S.text(326, 396, "갈 곳이 없어 버려짐", 14, "bad", bold=True, on=(5, 5))
