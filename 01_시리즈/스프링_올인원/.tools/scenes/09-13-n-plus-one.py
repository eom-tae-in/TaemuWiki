from anim import Scene

S = Scene(
    "N+1: 회원마다 한 번씩 묻던 SELECT가 IN 한 번으로 묶이는 장면",
    "주문 목록을 한 번 조회하면 주문 5건이 오고, 회원 자리에는 프록시가 들어 있다. 반복문이 회원 이름을 읽을 때마다 "
    "SELECT가 한 번씩, 모두 다섯 번 더 나간다(1+5=6번). batch size를 켜면 첫 회원을 읽는 순간 대기 중인 회원 번호 다섯 개를 "
    "모아 IN 쿼리 한 번으로 가져와 전체가 2번으로 끝난다.",
    [(2.0, "① 주문 목록 조회: SELECT 1번. 회원 자리는 아직 비어 있어요(프록시)"),
     (3.2, "② 이름을 읽을 때마다 SELECT가 한 번씩… 회원 5명이면 5번 더"),
     (1.4, "③ 합계 6번. 회원이 100명이면 101번이 돼요"),
     (2.6, "④ batch size를 켜면: 첫 접근 때 대기 중인 번호를 모아 IN 한 번"),
     (1.4, "⑤ 합계 2번. 코드는 그대로인데 왕복이 줄었어요")],
    h=470, head="주문 5건의 회원 이름 읽기")

S.panel(24, 62, 300, 318, "애플리케이션 (영속성 컨텍스트)")
S.panel(560, 62, 216, 318, "데이터베이스")
S.box(590, 100, 156, 60, "orders", "5행", "aux")
S.box(590, 250, 156, 60, "member", "5행", "aux")
ys = [100 + i * 56 for i in range(5)]
for i, y in enumerate(ys):
    S.box(44, y, 100, 42, f"주문 {i + 1}", color="flow", on=(1, 5))
    S.box(176, y, 128, 42, "회원 ?", "프록시", "aux", on=(1, 1), dash=True, size=13)
    S.line(144, y + 21, 176, y + 21)
S.arrow(328, 124, 586, 124, "flow", "select … from orders", on=(1, 1), mono=True)
S.dot([(586, 142), (330, 142)], 1, "flow", "주문 5건", start=0.35, end=0.95)
for i, y in enumerate(ys):
    a, b = i / 5, (i + 1) / 5
    S.box(176, y, 128, 42, "회원 ?", "프록시", "aux", on=(2, 2), dash=True, size=13)
    S.dot([(308, y + 21), (588, 280), (308, y + 21)], 2, "bad", f"id={i + 1}", start=a, end=b - 0.02)
S.text(400, 402, "select … from member where id=?   × 5", 12, "bad", mono=True, bold=True, on=(2, 3))
for i, y in enumerate(ys):
    S.box(176, y, 128, 42, f"손님{i + 1}", color="bad", on=(3, 3), size=13)
S.box(352, 200, 180, 84, "1 + 5 = 6번", "네트워크 왕복도 6번", "bad", on=(3, 3), size=20)
for i, y in enumerate(ys):
    S.box(176, y, 128, 42, "회원 ?", "프록시", "aux", on=(4, 4), dash=True, size=13)
S.dot([(308, 212), (588, 280)], 4, "ok", "id in (1,2,3,4,5)", start=0.15, end=0.5)
S.dot([(588, 280), (308, 212)], 4, "ok", "회원 5명", start=0.55, end=0.95)
S.text(400, 402, "select … from member where id in (?,?,?,?,?)", 12, "ok", mono=True, bold=True, on=(4, 5))
for i, y in enumerate(ys):
    S.box(176, y, 128, 42, f"손님{i + 1}", color="ok", on=(5, 5), size=13)
S.box(352, 200, 180, 84, "1 + 1 = 2번", "주문 1번 + 회원 1번", "ok", on=(5, 5), size=20)
