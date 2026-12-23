from anim import Scene

S = Scene(
    "리포지토리 프록시: 인터페이스 하나가 진짜 객체가 되고, 호출이 세 갈래로 나뉘는 장면",
    "MenuRepository 인터페이스를 선언하면 시작할 때 RepositoryFactory가 읽어 JDK 프록시를 만든다. "
    "findByName 호출은 프록시 안의 쿼리 메서드 실행기로 가서 JPQL이 되고, save 호출은 기본 구현 SimpleJpaRepository로, "
    "직접 만든 메서드 hello 호출은 커스텀 조각 MenuExtraImpl로 간다.",
    [(2.2, "① 우리가 쓴 건 인터페이스뿐이에요. 구현 클래스는 없어요"),
     (2.4, "② 시작할 때 팩토리가 인터페이스를 읽고 프록시 객체를 만들어 빈으로 등록해요"),
     (2.4, "③ findByName(…)은 이름을 해석해 둔 쿼리 메서드가 처리해요"),
     (2.4, "④ save(…)처럼 물려받은 메서드는 기본 구현 SimpleJpaRepository로"),
     (2.6, "⑤ 내가 만든 메서드는 내가 만든 조각(Impl)으로 가요")],
    h=470, head="MenuRepository를 부르면 누가 대답할까?")

S.box(30, 84, 220, 118, "", color="flow")
S.text(140, 108, "interface MenuRepository", 14, "flow", bold=True, mono=True)
S.text(140, 134, "save(…)  ← 물려받음\nfindByName(…)\nhello()  ← MenuExtra", 13, "ink", mono=True)
S.box(300, 84, 190, 60, "RepositoryFactory", "시작할 때 한 번", "aux", on=(2, 2))
S.arrow(252, 114, 298, 114, "aux", on=(2, 2))
S.arrow(395, 146, 395, 226, "aux", on=(2, 2))
S.text(425, 190, "만들기", 13, "aux", on=(2, 2))
S.box(300, 230, 190, 150, "", color="warn", on=(2, 5))
S.text(395, 254, "JDK 프록시", 16, "warn", bold=True, on=(2, 5))
S.text(395, 280, "예외 변환 · 트랜잭션\n↓\n쿼리 메서드인가?\n↓\n구현이 있는 조각은?", 13, "ink", on=(2, 5))
S.box(30, 280, 190, 54, "MenuService", "repository.…()", "flow", on=(3, 5))
S.arrow(222, 307, 298, 307, "flow", on=(3, 5))
S.box(560, 90, 210, 72, "쿼리 메서드", "JPQL로 바꿔 실행", "ok", on=(3, 5))
S.box(560, 210, 210, 72, "SimpleJpaRepository", "기본 구현 (save, findById…)", "ok", on=(4, 5))
S.box(560, 326, 210, 72, "MenuExtraImpl", "내가 쓴 코드", "ok", on=(5, 5))
S.dot([(222, 300), (395, 300), (490, 250), (560, 130)], 3, "ok", "findByName", start=0.1, end=0.8)
S.dot([(222, 300), (395, 300), (560, 246)], 4, "ok", "save", start=0.1, end=0.8)
S.dot([(222, 300), (395, 320), (560, 362)], 5, "ok", "hello", start=0.1, end=0.75)
