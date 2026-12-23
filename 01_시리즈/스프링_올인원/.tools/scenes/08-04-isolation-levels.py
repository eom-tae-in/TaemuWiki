from anim import Scene

S = Scene(
    "격리 수준에 따라 같은 재고가 다르게 보이는 과정",
    "정산 트랜잭션이 재고를 읽는 동안 주문 트랜잭션이 재고를 바꾼다. READ UNCOMMITTED는 커밋 전 값까지 보고, READ COMMITTED는 커밋된 최신 값을 보며, "
    "REPEATABLE READ는 처음 찍은 사진을 끝까지 본다. 읽고 계산해 쓰는 갱신은 덮어쓰기로 사라질 수 있다.",
    [(3.0, "① 정산이 라떼 재고를 읽어요. 셋 다 10이에요"),
     (3.4, "② 주문이 7로 바꿨지만 아직 커밋 전! 커밋 전 값을 보면 Dirty Read예요"),
     (3.4, "③ 주문이 커밋했어요. 다시 읽으면 READ COMMITTED는 7이 보여요"),
     (3.4, "④ REPEATABLE READ는 처음 찍은 사진(옛 버전 10)을 계속 봐요"),
     (3.8, "⑤ 읽고 계산해 쓰면 사라지는 갱신! 두 잔 팔았는데 재고는 9예요"),
     (3.4, "⑥ 줄을 세우면 안전해요. 계산을 DB에 맡기거나 잠그고 읽어요")],
    h=500, head="같은 재고, 다른 숫자")

S.panel(24, 74, 310, 330, "정산 트랜잭션 (읽는 쪽)", on=(1, 4))
ROW = [("READ UNCOMMITTED", ["10", "7", "7", "7"]), ("READ COMMITTED", ["10", "10", "7", "7"]), ("REPEATABLE READ", ["10", "10", "10", "10"])]
for r, (n, vals) in enumerate(ROW):
    y = 108 + r * 96
    S.text(40, y + 14, n, 13, "ink", "start", True, on=(1, 4))
    for k, v in enumerate(vals):
        col = "bad" if (r == 0 and k == 1) else "warn" if v == "7" else "ok"
        S.box(40 + k * 72, y + 24, 64, 46, v, f"{k + 1}번째", col, on=(k + 1, 4), size=17)
S.panel(384, 74, 190, 330, "라떼 재고 (DB)", on=(1, 4))
S.box(400, 112, 158, 70, "10", "커밋된 값", "ok", on=(1, 2), size=22)
S.box(400, 112, 158, 70, "7", "커밋된 값", "ok", on=(3, 4), size=22)
S.box(400, 206, 158, 70, "7", "커밋 전!", "bad", on=(2, 2), size=22, dash=True)
S.box(400, 300, 158, 70, "10", "옛 버전 (undo)", "aux", on=(3, 4), size=22, dash=True)
S.box(620, 112, 156, 70, "주문 트랜잭션", "시작 전", "aux", on=(1, 1), size=14)
S.box(620, 112, 156, 70, "주문 트랜잭션", "update … = 7", "warn", on=(2, 2), size=14)
S.box(620, 112, 156, 70, "주문 트랜잭션", "commit", "ok", on=(3, 4), size=14)
S.dot([(400, 147), (330, 147)], 1, "ok", "10", start=0.2, end=0.8)
S.dot([(620, 160), (558, 235)], 2, "warn", "7", start=0.0, end=0.35)
S.dot([(400, 241), (330, 160), (180, 155)], 2, "bad", "커밋 전 7", start=0.4, end=0.9)
S.dot([(400, 147), (250, 251)], 3, "warn", "7", start=0.3, end=0.85)
S.dot([(400, 335), (330, 347)], 4, "ok", "사진 속 10", start=0.2, end=0.85)

S.box(320, 96, 160, 76, "9", "라떼 재고", "bad", on=(5, 5), size=24)
S.box(320, 96, 160, 76, "8", "라떼 재고", "ok", on=(6, 6), size=24)
for x, who in [(40, "주문 A"), (540, "주문 B")]:
    S.box(x, 96, 220, 60, who, "10을 읽었어요", "flow", on=(5, 5), size=15)
    S.box(x, 176, 220, 60, "10 − 1 = 9", "내 계산으로", "warn", on=(5, 5), size=15)
    S.box(x, 256, 220, 60, "update … set qty = 9", None, "bad", on=(5, 5), size=14, mono=True)
S.text(400, 362, "B가 A의 9 위에 또 9를 써요. A의 한 잔이 사라졌어요", 15, "bad", bold=True, on=(5, 5))
S.box(40, 96, 220, 60, "주문 A", "먼저 잠갔어요 🔒", "ok", on=(6, 6), size=15)
S.box(540, 96, 220, 60, "주문 B", "A가 끝나길 기다려요", "warn", on=(6, 6), size=15)
S.box(60, 210, 680, 50, "update stock set qty = qty - 1 where menu = ? and qty > 0", "계산을 DB에 맡기기", "ok", on=(6, 6), size=14, mono=True)
S.box(60, 276, 680, 50, "select … for update", "읽을 때부터 잠그기", "ok", on=(6, 6), size=14, mono=True)
S.box(60, 342, 680, 50, "update … where id = ? and version = ?", "버전이 다르면 다시", "ok", on=(6, 6), size=14, mono=True)
S.dot([(260, 126), (320, 126)], 6, "ok", "−1", start=0.05, end=0.35)
S.dot([(540, 126), (480, 126)], 6, "ok", "−1", start=0.5, end=0.85)
