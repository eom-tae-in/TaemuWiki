from anim import Scene

S = Scene(
    "낙관적 락: 같은 버전을 읽은 두 사람 중 늦은 쪽이 튕겨 나가는 장면",
    "원두 재고 10개, version 0. 트랜잭션 A와 B가 동시에 읽어 둘 다 수량 10, version 0을 들고 있다. A가 먼저 "
    "where version=0 조건으로 9를 쓰고 version이 1이 된다. 뒤늦은 B의 UPDATE도 version=0을 찾지만 이미 1이라 "
    "0행이 바뀌고 ObjectOptimisticLockingFailureException이 난다. B는 다시 읽어(9, version 1) 재시도하고 8, version 2로 성공한다.",
    [(2.0, "① 두 트랜잭션이 같은 재고를 읽어요. 둘 다 10개, version 0"),
     (2.2, "② A가 먼저 커밋: version이 0인 행을 찾아 9개로 바꾸고 version을 1로"),
     (2.4, "③ B도 version 0인 행을 찾지만 이미 1이에요. 바뀐 행이 0개 → 예외"),
     (2.6, "④ B는 새로 읽고(9개, version 1) 다시 시도해서 성공")],
    h=420, head="낙관적 락 @Version")

S.box(40, 80, 190, 110, "", color="flow")
S.text(135, 106, "트랜잭션 A", 15, "flow", bold=True)
S.box(570, 80, 190, 110, "", color="warn")
S.text(665, 106, "트랜잭션 B", 15, "warn", bold=True)
S.box(290, 170, 220, 120, "", color="aux")
S.text(400, 196, "DB · 원두 재고", 15, "ink", bold=True)
S.text(135, 136, "읽음: 10개\nversion 0", 14, "ink", on=(1, 1), mono=True)
S.text(665, 136, "읽음: 10개\nversion 0", 14, "ink", on=(1, 3), mono=True)
S.text(400, 228, "수량 10\nversion 0", 17, "ink", bold=True, on=(1, 1), mono=True)
S.dot([(290, 230), (135, 150)], 1, "flow", "10 · v0", start=0.15, end=0.7)
S.dot([(510, 230), (665, 150)], 1, "warn", "10 · v0", start=0.15, end=0.7)
S.text(135, 136, "9개로 저장\n커밋 ✔", 14, "ok", on=(2, 4), bold=True)
S.arrow(180, 192, 288, 236, "ok", on=(2, 2))
S.text(400, 332, "update … set qty=9, version=1 where id=1 and version=0   → 1행", 13, "ok", bold=True, mono=True, on=(2, 2))
S.text(400, 228, "수량 9\nversion 1", 17, "ok", bold=True, on=(2, 3), mono=True)
S.arrow(620, 192, 512, 236, "bad", on=(3, 3))
S.text(400, 332, "update … set qty=9, version=1 where id=1 and version=0   → 0행", 13, "bad", bold=True, mono=True, on=(3, 3))
S.box(570, 252, 190, 56, "튕겨 나감", "OptimisticLockingFailure", "bad", on=(3, 3))
S.text(665, 136, "다시 읽음: 9개\nversion 1", 14, "ok", on=(4, 4), mono=True)
S.dot([(510, 230), (640, 192)], 4, "warn", "9 · v1", start=0.02, end=0.3)
S.arrow(620, 192, 512, 236, "ok", on=(4, 4))
S.text(400, 332, "update … set qty=8, version=2 where id=1 and version=1   → 1행", 13, "ok", bold=True, mono=True, on=(4, 4))
S.text(400, 228, "수량 8\nversion 2", 17, "ok", bold=True, on=(4, 4), mono=True)
