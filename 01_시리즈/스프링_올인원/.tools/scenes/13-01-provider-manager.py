from anim import Scene

S = Scene(
    "미인증 요청서가 담당자를 거쳐 인증된 토큰이 되는 과정",
    "인증 필터가 아이디와 비밀번호로 미인증 토큰을 만들어 ProviderManager에게 맡긴다. 매니저는 담당자들에게 차례로 처리할 수 있는지 묻고, 비밀번호 담당이 사용자를 찾아 대조한다. "
    "성공하면 비밀번호를 지운 인증된 토큰이 돌아가고 필터가 저장한다.",
    [(2.8, "① 필터가 아이디·비밀번호로 '미인증' 요청서를 만들어요"),
     (2.6, "② 창구(ProviderManager)에 맡겨요. 누가 검사하는지는 몰라요"),
     (3.4, "③ 담당자에게 차례로 물어요. 이런 요청서, 처리할 수 있나요?"),
     (3.8, "④ 비밀번호 담당이 사용자를 찾고 해시를 대조해요"),
     (3.0, "⑤ 성공! 비밀번호는 지우고 '인증된' 토큰을 돌려줘요"),
     (3.0, "⑥ 필터가 SecurityContext에 담아 저장해요")],
    h=490, head="요청서가 신분증이 되기까지")

S.box(24, 96, 170, 80, "인증 필터", "POST /login", "aux", size=15)
S.box(24, 96, 170, 80, "인증 필터", "요청서 쓰는 중", "flow", on=(1, 1), size=15)
S.box(24, 96, 170, 80, "인증 필터", "저장 완료", "ok", on=(6, 6), size=15)
S.panel(24, 210, 170, 194, "토큰")
S.box(40, 244, 138, 40, "taein", None, "ink", on=(1, 6), size=14)
S.box(40, 292, 138, 40, "coffee1234", None, "warn", on=(1, 4), size=14, mono=True)
S.box(40, 292, 138, 40, "(지움)", None, "aux", on=(5, 6), size=14, dash=True)
S.box(40, 340, 138, 48, "미인증", "authenticated=false", "bad", on=(1, 4), size=14)
S.box(40, 340, 138, 48, "인증됨 ✓", "ROLE_BARISTA", "ok", on=(5, 6), size=14)
S.box(260, 96, 190, 80, "ProviderManager", "접수 창구", "aux", size=15)
S.box(260, 96, 190, 80, "ProviderManager", "누가 할 수 있죠?", "ok", on=(2, 3), size=15)
S.box(260, 96, 190, 80, "ProviderManager", "비밀번호 지우기 · 이벤트", "ok", on=(5, 5), size=15)
S.box(260, 226, 190, 66, "KioskPinProvider", "PIN 담당", "aux", size=14)
S.box(260, 226, 190, 66, "KioskPinProvider", "제 일이 아니에요", "bad", on=(3, 3), size=14)
S.box(260, 324, 190, 66, "DaoAuthentication\nProvider", "비밀번호 담당", "aux", size=13)
S.box(260, 324, 190, 66, "DaoAuthentication\nProvider", "제가 할게요!", "ok", on=(3, 4), size=13)
S.box(540, 226, 236, 66, "UserDetailsService", "사용자 찾기", "aux", size=14)
S.box(540, 226, 236, 66, "UserDetailsService", "taein · {bcrypt}$2a$10$…", "ok", on=(4, 4), size=14)
S.box(540, 324, 236, 66, "PasswordEncoder", "비밀번호 대조", "aux", size=14)
S.box(540, 324, 236, 66, "PasswordEncoder", "맞아요 ✓", "ok", on=(4, 4), size=14)
S.box(540, 96, 236, 80, "SecurityContext", "비어 있음", "aux", on=(1, 5), size=15, dash=True)
S.box(540, 96, 236, 80, "SecurityContext", "태인 · 바리스타", "ok", on=(6, 6), size=15)
S.dot([(109, 176), (109, 244)], 1, "flow", "요청서", start=0.2, end=0.75)
S.dot([(194, 136), (260, 136)], 2, "flow", "요청서", start=0.15, end=0.75)
S.dot([(355, 176), (355, 240)], 3, "flow", "supports?", start=0.02, end=0.35)
S.dot([(440, 176), (440, 338)], 3, "flow", "supports?", start=0.45, end=0.88)
S.dot([(450, 345), (540, 262)], 4, "flow", "taein?", start=0.02, end=0.4)
S.dot([(450, 365), (540, 357)], 4, "flow", "coffee1234 = $2a…?", start=0.48, end=0.9)
S.dot([(355, 324), (355, 170)], 5, "ok", "성공", start=0.02, end=0.4)
S.dot([(260, 136), (194, 136)], 5, "ok", "인증된 토큰", start=0.5, end=0.92)
S.dot([(194, 116), (400, 82), (560, 110)], 6, "ok", "인증된 토큰", start=0.1, end=0.75)
