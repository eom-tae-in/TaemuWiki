from anim import Scene

S = Scene(
    "값만 바꿨는데 UPDATE가 나가는 과정",
    "조회한 엔티티는 1차 캐시에 스냅샷과 함께 보관된다. 서비스가 필드 값을 바꿔도 SQL은 없다. 커밋 직전 플러시가 현재 값과 스냅샷을 비교해 "
    "다른 엔티티만 UPDATE로 만들고, 커밋한 뒤 컨텍스트를 닫는다.",
    [(2.8, "① 캐시에 없으니 SELECT로 읽어 라떼 객체를 만들어요"),
     (3.0, "② 1차 캐시에 넣으면서 그 순간의 값을 사진으로 남겨요"),
     (3.0, "③ latte.price = 4800. 자바 필드만 바뀌고 SQL은 없어요"),
     (2.4, "④ 메서드가 끝나 커밋하려면, 먼저 플러시!"),
     (3.0, "⑤ 지금 값과 사진을 견줘요. 가격이 달라요!"),
     (3.0, "⑥ 달라진 것만 UPDATE를 만들어 보내요"),
     (2.8, "⑦ 커밋하고 컨텍스트를 닫아요. 라떼는 이제 준영속이에요")],
    h=490, head="사진과 비교해요")

S.box(24, 180, 140, 76, "MenuService", None, "ink", size=15)
S.box(24, 180, 140, 76, "MenuService", "find(라떼)", "flow", on=(1, 1), size=15)
S.box(24, 180, 140, 76, "MenuService", "price = 4800", "warn", on=(3, 3), size=15)
S.box(24, 180, 140, 76, "MenuService", "끝! 커밋", "ok", on=(4, 4), size=15)
S.panel(206, 72, 366, 340, "영속성 컨텍스트", on=(1, 6))
S.box(206, 72, 366, 340, "", None, "aux", on=(7, 7), dash=True)
S.text(389, 250, "닫혔어요", 16, "aux", bold=True, on=(7, 7))
S.text(300, 122, "1차 캐시 (Menu, 2)", 13, "aux", on=(1, 6)); S.text(484, 122, "사진 (스냅샷)", 13, "aux", on=(1, 6))
for r, (n, v, nv) in enumerate([("이름", "라떼", "라떼"), ("가격", "4500", "4800"), ("품절", "false", "false")]):
    y = 134 + r * 58
    ch = n == "가격"
    S.box(222, y, 156, 48, v, n, "ok", on=(2, 2) if ch else (2, 6), size=16)
    if ch:
        S.box(222, y, 156, 48, nv, n, "warn", on=(3, 6), size=16)
    S.box(406, y, 150, 48, v, n, "aux", on=(2, 6), size=16, dash=True)
    S.text(392, y + 30, "≠" if ch else "=", 20, "bad" if ch else "ok", bold=True, on=(5, 6))
S.box(222, 330, 334, 62, "update menu set … price=4800", "where id = 2", "flow", on=(6, 6), size=14, mono=True)
S.box(222, 330, 334, 62, "플러시", "모든 영속 엔티티를 살펴봐요", "warn", on=(4, 5), size=15)
S.box(616, 164, 160, 108, "데이터베이스", "라떼 4500", "aux", on=(1, 5), size=15)
S.box(616, 164, 160, 108, "데이터베이스", "라떼 4800", "warn", on=(6, 6), size=15)
S.box(616, 164, 160, 108, "데이터베이스", "라떼 4800 확정", "ok", on=(7, 7), size=15)
S.box(24, 300, 140, 60, "라떼 객체", "준영속", "aux", on=(7, 7), size=14, dash=True)
S.dot([(164, 210), (389, 90), (616, 200)], 1, "flow", "select", start=0.05, end=0.5)
S.dot([(616, 230), (300, 230)], 1, "ok", "라떼", start=0.55, end=0.92)
S.dot([(378, 216), (406, 216)], 2, "ok", "찰칵", start=0.2, end=0.7)
S.dot([(164, 218), (222, 218)], 3, "warn", "4800", start=0.05, end=0.45)
S.dot([(164, 236), (222, 355)], 4, "flow", "커밋할게요", start=0.1, end=0.65)
S.dot([(556, 361), (690, 272)], 6, "flow", "UPDATE", start=0.1, end=0.65)
S.dot([(164, 236), (389, 400), (616, 250)], 7, "ok", "commit", start=0.05, end=0.6)
