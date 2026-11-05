"""23-04 트랜잭션과 격리 수준 — 원자성, 더티 리드, 반복 불가능한 읽기, 팬텀, 갱신 손실, 쓰기 왜곡 (H2·PostgreSQL 실측)"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "같은 데이터를 동시에 만질 때", "트랜잭션과 격리 수준",
         "autoCommit이 켜진 채 계좌 A에서 30을 빼고 장애가 나면 30원이 사라졌고, 트랜잭션으로 묶어 롤백하면 그대로였어요. "
         "두 세션을 나란히 돌려 이상 현상을 쟀어요. A가 999로 바꾸고 커밋 전에 B가 READ UNCOMMITTED로 읽자 H2는 999(더티 리드), PostgreSQL은 100이었어요. "
         "B가 두 번 읽는 사이 A가 100을 200으로 커밋하면 READ COMMITTED에선 100 다음 200, REPEATABLE READ에선 100, 100이었어요. 재고 있는 상품 수도 READ COMMITTED에서 2에서 3으로 늘었고(팬텀) REPEATABLE READ에선 2 그대로였어요. "
         "재고 10을 A와 B가 각자 읽고 9로 저장하면 B는 A가 커밋할 때까지 기다렸다가 READ COMMITTED에선 덮어써서 최종 9(갱신 손실), REPEATABLE READ에선 40001 오류였어요. qty = qty - 1이나 버전 열로 해결돼요. "
         "당직 의사 2명이 각자 '2명이니 나는 빠져도 된다'고 하면 REPEATABLE READ에선 둘 다 커밋돼 0명이 됐고(쓰기 왜곡), PostgreSQL SERIALIZABLE만 B의 커밋을 40001로 막아 1명이 남았어요. H2의 SERIALIZABLE은 막지 못했어요.",
         scenes=[(5.0, "① 원자성: 전부 아니면 전무"),
                 (5.0, "② 더티 리드: 커밋 안 된 값을 읽기"),
                 (5.0, "③ 반복 불가능한 읽기: 두 번 읽으니 달라요"),
                 (4.8, "④ 팬텀: 없던 행이 나타나요"),
                 (6.0, "⑤ 갱신 손실: 읽고-계산하고-쓰기의 함정"),
                 (6.0, "⑥ 쓰기 왜곡: 각자 옳은데 합치면 틀려요"),
                 (6.4, "⑦ 격리 수준 × 이상 현상 (실측 요약)")])
ALL = list(range(1, 8))
AX, BX, DX = 44, 520, 300      # 세션 A 칸, 세션 B 칸, 가운데 DB 칸


def strip(code, show, size=11.6, color="yellow"):
    line, fill = C[color]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.2, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def mono(x, y, s, size=10.6, color=TEXT, weight=None, anchor="start"):
    return a.text(x, y, s.replace(" ", NB), size=size, mono=True, color=color, weight=weight, anchor=anchor)


def lanes(show, a_label="세션 A", b_label="세션 B", d_label="DB에 커밋된 값"):
    a.add(a.box(AX, 110, 236, 26, "blue", a_label, size=11.5, bold=True) + a.box(BX, 110, 236, 26, "orange", b_label, size=11.5, bold=True)
          + a.box(DX, 110, 200, 26, "gray", d_label, size=11, bold=True), show=show)


def step(row, x, text, col, show, w=236):
    y = 146 + row * 40
    line, fill = C[col]
    a.add(a.rect(x, y, w, 32, fill, line, rx=6, sw=1.2) + mono(x + 10, y + 21, text, weight="700"), show=show)


def dbv(row, text, show, col="gray"):
    y = 146 + row * 40
    line, fill = C[col]
    a.add(a.rect(DX + 40, y + 4, 120, 24, fill, line, rx=12, sw=1.2) + mono(DX + 100, y + 20.5, text, anchor="middle", weight="700", color=line if col != "gray" else TEXT), show=show)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# 장면 1: 원자성
lanes([1], "autoCommit=true (기본)", "트랜잭션 + rollback", "")
for k, (ta, tb) in enumerate([("UPDATE A -= 30  → 즉시 커밋", "setAutoCommit(false)"), ("장애 발생 (B에 더하기 전)", "UPDATE A -= 30  (아직 커밋 아님)"), ("A=70, B=0  → 30원 사라짐", "장애 발생 → rollback()"), ("", "A=100, B=0  → 그대로")]):
    if ta:
        step(k, AX, ta, "red" if k >= 1 else "blue", [1])
    step(k, BX, tb, "green" if k == 3 else "orange", [1])
a.add(a.text(DX + 100, 220, "같은 장애,", size=11.5, anchor="middle", color=SUB) + a.text(DX + 100, 240, "다른 결과", size=11.5, anchor="middle", color=SUB), show=[1])
strip("c.setAutoCommit(false); … c.commit();   // 실패하면 c.rollback();", [1])
note(["트랜잭션은 여러 문장을 '하나처럼' 묶어요: 모두 반영(commit)되거나 모두 취소(rollback)돼요(원자성).",
      "JDBC의 기본 autoCommit=true는 문장 하나가 곧 트랜잭션이라, 두 문장 사이의 장애가 반쪽 결과를 남겨요(실측 30원 사라짐).",
      "세이브포인트로 트랜잭션 안의 일부만 되돌릴 수도 있어요(실측: 실패한 품목만 취소하고 주문은 커밋)."], [1], "blue")

# 장면 2: 더티 리드
lanes([2])
step(0, AX, "UPDATE balance = 999", "blue", [2]); dbv(0, "100", [2])
step(1, BX, "READ UNCOMMITTED로 SELECT", "orange", [2])
step(2, BX, "H2: 999  /  PostgreSQL: 100", "red", [2])
step(3, AX, "ROLLBACK", "blue", [2]); dbv(3, "100", [2])
a.add(a.text(BX, 316, "H2의 B는 한 번도 커밋된 적 없는 999를 봤어요", size=11, color=C["red"][0], weight="700"), show=[2])
strip("b.setTransactionIsolation(Connection.TRANSACTION_READ_UNCOMMITTED);", [2])
note(["더티 리드: 다른 트랜잭션이 아직 커밋하지 않은 값을 읽는 것. 그 값은 롤백되면 '존재한 적 없는 값'이 돼요.",
      "실측: H2는 READ UNCOMMITTED에서 999를 읽었고, PostgreSQL은 이 수준을 READ COMMITTED로 다뤄 100을 읽었어요.",
      "실무에서 READ UNCOMMITTED를 쓸 일은 거의 없어요."], [2], "red")

# 장면 3: 반복 불가능한 읽기
lanes([3])
step(0, BX, "SELECT balance → 100", "orange", [3]); dbv(0, "100", [3])
step(1, AX, "UPDATE = 200; COMMIT", "blue", [3]); dbv(1, "200", [3], "blue")
step(2, BX, "SELECT balance → ?", "orange", [3])
a.add(a.rect(BX, 266, 236, 54, C["yellow"][1], C["yellow"][0], rx=6, sw=1.2)
      + mono(BX + 10, 286, "READ COMMITTED  → 200 (바뀜)", weight="700", color=C["red"][0])
      + mono(BX + 10, 308, "REPEATABLE READ → 100 (그대로)", weight="700", color=C["green"][0]), show=[3])
note(["READ COMMITTED는 문장마다 '지금까지 커밋된 것'을 봐요. 그래서 같은 트랜잭션 안에서 두 번 읽은 값이 달라요.",
      "REPEATABLE READ(H2·PostgreSQL 모두 실측)는 트랜잭션의 첫 읽기 때 찍은 스냅샷을 끝까지 봐요(MVCC).",
      "H2와 PostgreSQL의 기본값은 READ COMMITTED, MySQL(InnoDB)은 REPEATABLE READ예요."], [3], "yellow")

# 장면 4: 팬텀
lanes([4])
step(0, BX, "count(qty > 0) → 2", "orange", [4]); dbv(0, "상품 3개", [4])
step(1, AX, "INSERT 상품 4(qty 3); COMMIT", "blue", [4]); dbv(1, "상품 4개", [4], "blue")
step(2, BX, "count(qty > 0) → ?", "orange", [4])
a.add(a.rect(BX, 266, 236, 54, C["yellow"][1], C["yellow"][0], rx=6, sw=1.2)
      + mono(BX + 10, 286, "READ COMMITTED  → 3 (늘어남)", weight="700", color=C["red"][0])
      + mono(BX + 10, 308, "REPEATABLE READ → 2", weight="700", color=C["green"][0]), show=[4])
note(["팬텀: 같은 조건으로 다시 세거나 찾으니 없던 행이 나타나는 것. 값이 바뀌는 게 아니라 '집합'이 바뀌어요.",
      "표준은 REPEATABLE READ에서 팬텀을 허용하지만, 스냅샷 방식인 H2·PostgreSQL은 막았어요(실측 2 → 2).",
      "잠금 방식 데이터베이스는 범위 잠금(갭 잠금)으로 막아요. 같은 이름의 수준이라도 동작이 데이터베이스마다 달라요."], [4], "yellow")

# 장면 5: 갱신 손실
lanes([5])
step(0, AX, "SELECT qty → 10", "blue", [5]); step(0, BX, "SELECT qty → 10", "orange", [5]); dbv(0, "10", [5])
step(1, AX, "UPDATE qty = 9", "blue", [5]); step(1, BX, "UPDATE qty = 9 … 대기(행 잠금)", "orange", [5])
step(2, AX, "COMMIT", "blue", [5]); dbv(2, "9", [5], "blue")
a.add(a.rect(BX, 226, 236, 94, C["yellow"][1], C["yellow"][0], rx=6, sw=1.2)
      + mono(BX + 10, 246, "A 커밋 뒤 B가 깨어나서(약 300ms)", weight="700")
      + mono(BX + 10, 268, "READ COMMITTED → 9로 덮어씀", weight="700", color=C["red"][0])
      + mono(BX + 10, 288, "  최종 9 (기대 8, 하나 사라짐)", color=C["red"][0])
      + mono(BX + 10, 310, "REPEATABLE READ → 40001 오류", weight="700", color=C["green"][0]), show=[5])
a.add(a.text(AX, 290, "해결: qty = qty - 1 (원자적) → 8", size=11.2, color=C["green"][0], weight="700")
      + a.text(AX, 312, "또는 WHERE version = 읽은 값 → B는 0행", size=11.2, color=C["green"][0], weight="700"), show=[5])
note(["갱신 손실: 각자 '읽고 → 자바에서 계산하고 → 쓰기'를 하면 나중 쓰기가 먼저 쓰기를 덮어써요.",
      "같은 행을 고치는 B는 A의 행 잠금 때문에 기다리지만, 깨어나서 자기가 예전에 계산한 9를 그대로 써요(실측 H2·PG 모두).",
      "원자적 갱신, SELECT … FOR UPDATE, 낙관적 잠금(버전 열), 또는 REPEATABLE READ의 직렬화 오류 + 재시도로 막아요."], [5], "orange")

# 장면 6: 쓰기 왜곡
lanes([6], "A (alice)", "B (bob)", "당직 수")
step(0, AX, "count(on_call) → 2", "blue", [6]); step(0, BX, "count(on_call) → 2", "orange", [6]); dbv(0, "2명", [6])
step(1, AX, "alice 빠짐 (UPDATE alice)", "blue", [6]); step(1, BX, "bob 빠짐 (UPDATE bob)", "orange", [6])
step(2, AX, "COMMIT", "blue", [6]); step(2, BX, "COMMIT → ?", "orange", [6])
a.add(a.rect(DX, 266, 456, 54, C["yellow"][1], C["yellow"][0], rx=6, sw=1.2)
      + mono(DX + 10, 286, "REPEATABLE READ(H2·PG), SERIALIZABLE(H2) → 둘 다 커밋, 0명", weight="700", color=C["red"][0])
      + mono(DX + 10, 308, "SERIALIZABLE(PostgreSQL) → B 커밋이 40001, 1명", weight="700", color=C["green"][0]), show=[6])
note(["쓰기 왜곡: 두 트랜잭션이 같은 조건을 읽고 '서로 다른 행'을 고쳐서, 각자는 옳은데 합치면 규칙이 깨져요.",
      "다른 행이라 잠금 충돌도 없고 스냅샷도 문제를 못 봐요. PostgreSQL의 SERIALIZABLE(SSI)은 읽기-쓰기 의존을 추적해 막았어요.",
      "H2의 SERIALIZABLE은 이름만 같고 막지 못했어요(실측). 막으려면 SELECT … FOR UPDATE로 읽은 행을 잠그거나 제약으로 표현해요."], [6], "red")

# 장면 7: 요약 표
HEAD = ["", "더티 리드", "반복 불가", "팬텀", "갱신 손실", "쓰기 왜곡"]
ROWS = [("READ UNCOMMITTED", ["H2 생김·PG 없음", "생김", "생김", "생김", "생김"]),
        ("READ COMMITTED", ["없음", "생김", "생김", "생김", "생김"]),
        ("REPEATABLE READ", ["없음", "없음", "없음(스냅샷)", "40001", "생김"]),
        ("SERIALIZABLE", ["없음", "없음", "없음", "40001", "PG만 40001"])]
xs = [44, 196, 312, 424, 532, 642]
for k, hname in enumerate(HEAD):
    a.add(a.text(xs[k] + (0 if k == 0 else 4), 128, hname, size=11.2, weight="700", color=MUTED), show=[7])
for r, (lvl, cells) in enumerate(ROWS):
    y = 140 + r * 58
    a.add(a.rect(40, y, 720, 50, "#FFFFFF", "#D6D2C8", rx=6, sw=1.1) + a.text(48, y + 30, lvl, size=11.4, weight="700"), show=[7])
    for k, cell in enumerate(cells):
        col = "green" if cell.startswith("없음") else "orange" if "40001" in cell else "red"
        line, fill = C[col]
        a.add(a.rect(xs[k + 1], y + 10, 106, 30, fill, line, rx=6, sw=1.1) + a.text(xs[k + 1] + 53, y + 30, cell, size=10.2, anchor="middle", weight="700", color=line), show=[7])
note(["H2 2.2와 PostgreSQL 16에서 같은 시나리오를 돌린 결과예요(40001 = 직렬화 실패, 재시도 대상).",
      "같은 수준 이름이라도 데이터베이스마다 막는 것이 달라요. 문서보다 실측과 테스트를 믿으세요.",
      "높은 격리는 '대기와 실패'를 늘려요 — 재시도 코드와 함께 써야 해요."], [7], "green")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "23-04_isolation.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
