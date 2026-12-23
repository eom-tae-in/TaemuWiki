from anim import Scene

S = Scene(
    "로그인 폼을 보낸 뒤 새 세션 쿠키를 받기까지",
    "로그인 필터는 POST /login만 가로챈다. 토큰을 만들어 인증을 맡기고, 성공하면 세션 번호를 새것으로 바꾼 뒤 로그인 정보를 세션에 저장한다. "
    "부가 작업을 마치고 원래 가려던 주소로 보내 준다.",
    [(3.0, "① POST /login만 가로채요. CSRF 검사는 이미 앞에서 끝났어요"),
     (3.2, "② 미인증 토큰을 만들어 인증 창구에 맡겨요"),
     (3.2, "③ 성공! 먼저 세션 번호를 새것으로 바꿔요 (세션 고정 방어)"),
     (3.0, "④ 로그인 정보를 세션에 저장해요"),
     (2.6, "⑤ remember-me 쿠키, 로그인 성공 이벤트 같은 부가 작업"),
     (3.4, "⑥ 원래 가려던 /orders로 보내요. 새 쿠키도 함께!")],
    h=480, head="로그인 한 번에 일어나는 일")

S.box(24, 90, 160, 80, "브라우저", "로그인 화면", "ink", on=(1, 5), size=15)
S.box(24, 90, 160, 80, "브라우저", "/orders로 이동", "ok", on=(6, 6), size=15)
S.box(24, 196, 160, 60, "🍪 JSESSIONID", "OLD", "warn", on=(1, 5), size=14)
S.box(24, 196, 160, 60, "🍪 JSESSIONID", "NEW", "ok", on=(6, 6), size=14)
S.box(260, 80, 240, 100, "UsernamePassword\nAuthenticationFilter", "POST /login 담당", "aux", size=14)
S.box(260, 80, 240, 100, "UsernamePassword\nAuthenticationFilter", "제가 받을게요", "flow", on=(1, 2), size=14)
S.box(576, 80, 200, 100, "인증 창구", "AuthenticationManager", "aux", size=15)
S.box(576, 80, 200, 100, "인증 창구", "태인 맞아요 ✓", "ok", on=(2, 2), size=15)
D = [(3, "세션 전략", "번호 바꾸기"), (4, "저장소", "로그인 정보 저장"), (5, "부가 작업", "쿠키 · 이벤트"), (6, "성공 처리기", "302 리다이렉트")]
for k, (st, n, s) in enumerate(D):
    x = 260 + k * 132
    S.box(x, 226, 120, 72, n, s, "aux", size=14)
    S.box(x, 226, 120, 72, n, s, "ok", on=(st, st), size=14)
    if k:
        S.arrow(x - 12, 262, x, 262, "aux")
S.panel(260, 322, 516, 88, "서버 세션")
S.box(276, 352, 230, 44, "번호: OLD", None, "warn", on=(1, 2), size=14)
S.box(276, 352, 230, 44, "번호: NEW", None, "ok", on=(3, 6), size=14)
S.box(522, 352, 238, 44, "로그인 정보 없음", None, "aux", on=(1, 3), size=14, dash=True)
S.box(522, 352, 238, 44, "태인 · ROLE_BARISTA", None, "ok", on=(4, 6), size=14)
S.dot([(184, 120), (260, 125)], 1, "flow", "아이디 · 비밀번호", start=0.1, end=0.8)
S.dot([(500, 115), (576, 115)], 2, "flow", "미인증 토큰", start=0.05, end=0.42)
S.dot([(576, 148), (500, 148)], 2, "ok", "인증된 토큰", start=0.52, end=0.92)
S.dot([(340, 180), (320, 235)], 3, "ok", "토큰", start=0.0, end=0.3)
S.dot([(320, 298), (390, 360)], 3, "ok", "OLD → NEW", start=0.4, end=0.85)
S.dot([(452, 298), (640, 360)], 4, "ok", "태인", start=0.15, end=0.75)
S.dot([(584, 226), (640, 200)], 5, "flow", "로그인했어요!", start=0.15, end=0.75)
S.dot([(716, 226), (540, 205), (184, 150)], 6, "ok", "302 /orders + 🍪 NEW", start=0.05, end=0.75)
