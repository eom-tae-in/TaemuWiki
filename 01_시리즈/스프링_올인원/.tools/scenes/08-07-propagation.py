from anim import Scene

S = Scene(
    "안쪽의 rollback-only 표시가 바깥 커밋을 무너뜨리는 과정",
    "주문 서비스가 트랜잭션을 시작하고 감사 로그 서비스가 같은 트랜잭션에 참여한다. 안쪽이 실패하면 직접 롤백하지 못하고 커넥션에 표시만 남긴다. "
    "바깥이 예외를 잡고 커밋하려 해도 표시 때문에 전부 롤백되고 UnexpectedRollbackException이 난다.",
    [(2.8, "① order()가 물리 트랜잭션을 시작해요. 커넥션 A 하나"),
     (3.0, "② log()도 REQUIRED라 새로 열지 않고 참여해요"),
     (3.4, "③ log()가 실패! 시작한 쪽이 아니라서 '롤백만 가능' 도장만 찍어요"),
     (3.0, "④ order()가 예외를 잡았어요. 이제 괜찮을 것 같지만…"),
     (3.2, "⑤ 커밋하려는 순간 도장이 보여요. 커밋 대신 전부 롤백!"),
     (3.6, "⑥ 호출자에게 UnexpectedRollbackException. 주문도 로그도 없어요")],
    h=490, head="잡아도 못 살려요")

S.box(24, 190, 110, 66, "호출자", None, "ink", size=15)
S.box(24, 190, 110, 66, "호출자", "커밋 안 됨!", "bad", on=(6, 6), size=15)
S.box(170, 72, 400, 340, "", None, "aux", on=(5, 6), fill="#FFFFFF", dash=True)
S.box(170, 72, 400, 340, "", None, "flow", on=(1, 4), fill="#FFFFFF")
S.text(186, 96, "OrderService.order()  ·  REQUIRED", 14, "flow", "start", True)
S.box(190, 116, 170, 50, "주문 저장", "insert orders", "ok", on=(1, 4), size=14)
S.box(190, 116, 170, 50, "주문 저장", "취소됨", "aux", on=(5, 6), size=14, dash=True)
S.box(200, 190, 340, 120, "", None, "warn", on=(2, 2), fill="#FFF4E6")
S.box(200, 190, 340, 120, "", None, "bad", on=(3, 6), fill="#FFF5F5")
S.text(216, 214, "AuditService.log()  ·  REQUIRED", 14, "warn", "start", True, on=(2, 6))
S.box(216, 228, 308, 62, "참여: 같은 커넥션 A", "새 트랜잭션이 아니에요", "warn", on=(2, 2), size=14)
S.box(216, 228, 308, 62, "RuntimeException", "로그 저장 실패", "bad", on=(3, 6), size=14)
S.box(200, 334, 340, 56, "try { log() } catch { … }", "잡았으니 계속 진행", "ok", on=(4, 4), size=14, mono=True)
S.box(200, 334, 340, 56, "commit()", "도장이 있네요 → 롤백", "bad", on=(5, 6), size=14, mono=True)
S.panel(610, 72, 166, 340, "보관함")
S.box(626, 110, 134, 110, "커넥션 A", "진행 중", "flow", on=(1, 4), size=16)
S.box(626, 110, 134, 110, "커넥션 A", "롤백됨", "bad", on=(5, 6), size=16)
S.box(626, 250, 134, 66, "rollback-only", "도장", "bad", on=(3, 6), size=14, mono=True)
S.dot([(134, 223), (190, 141)], 1, "flow", "order()", start=0.05, end=0.5)
S.dot([(626, 165), (360, 141)], 1, "ok", "A", start=0.55, end=0.9)
S.dot([(626, 180), (524, 250)], 2, "ok", "A도 같이 써요", start=0.2, end=0.75)
S.dot([(524, 262), (626, 283)], 3, "bad", "쾅!", start=0.35, end=0.75)
S.dot([(370, 290), (370, 345)], 4, "bad", "예외", start=0.1, end=0.6)
S.dot([(540, 362), (690, 316)], 5, "flow", "commit", start=0.05, end=0.45)
S.dot([(690, 260), (690, 200)], 5, "bad", "안 돼요", start=0.5, end=0.9)
S.dot([(200, 362), (79, 256)], 6, "bad", "예외", start=0.05, end=0.6)
