from anim import Scene

S = Scene(
    "요청이 톰캣 필터에서 보안 필터 체인을 거쳐 컨트롤러로 가는 길",
    "톰캣의 필터 줄 가운데 DelegatingFilterProxy가 스프링 빈 FilterChainProxy에게 일을 넘긴다. FilterChainProxy는 주소가 맞는 첫 체인 하나를 골라 보안 필터를 차례로 실행하고, "
    "통과하면 원래 줄로 돌아와 DispatcherServlet에 닿는다. 끝나면 보안 정보를 스레드에서 지운다.",
    [(2.8, "① 톰캣이 필터를 줄 순서대로 불러요"),
     (3.0, "② 대리 필터는 스프링 빈 FilterChainProxy에게 넘겨요"),
     (3.2, "③ 체인을 위에서부터 맞춰 봐요. 처음 맞는 하나만 골라요"),
     (3.2, "④ 고른 체인의 보안 필터를 차례로 지나요. 여기서 막힐 수도 있어요"),
     (3.0, "⑤ 다 통과하면 원래 줄로 돌아와 컨트롤러로 가요"),
     (3.2, "⑥ 응답이 끝나면 보안 정보를 스레드에서 지워요")],
    h=500, head="톰캣에서 스프링으로")

S.panel(24, 74, 752, 110, "톰캣 (서블릿 컨테이너)")
T = [(44, "문자 인코딩\n필터"), (194, "Delegating\nFilterProxy"), (390, "다른 필터"), (580, "Dispatcher\nServlet")]
for x, n in T:
    S.box(x, 106, 140, 60, n, None, "aux", size=14)
S.box(44, 106, 140, 60, "문자 인코딩\n필터", None, "ok", on=(1, 1), size=14)
S.box(194, 106, 140, 60, "Delegating\nFilterProxy", None, "ok", on=(2, 2), size=14)
S.box(390, 106, 140, 60, "다른 필터", None, "ok", on=(5, 5), size=14)
S.box(580, 106, 140, 60, "Dispatcher\nServlet", "→ 컨트롤러", "ok", on=(5, 5), size=13)
S.panel(24, 204, 752, 222, "스프링 컨테이너")
S.box(44, 240, 190, 76, "FilterChainProxy", "체인 고르는 사람", "aux", size=15)
S.box(44, 240, 190, 76, "FilterChainProxy", "/api/menus는 누구 담당?", "ok", on=(2, 3), size=15)
S.box(44, 240, 190, 76, "FilterChainProxy", "clearContext()", "warn", on=(6, 6), size=15)
S.box(44, 340, 190, 64, "이 스레드의 보안 정보", "비어 있음", "aux", on=(1, 3), size=13, dash=True)
S.box(44, 340, 190, 64, "이 스레드의 보안 정보", "태인 · 바리스타", "ok", on=(4, 5), size=13)
S.box(44, 340, 190, 64, "이 스레드의 보안 정보", "깨끗이 비움", "aux", on=(6, 6), size=13, dash=True)
for y, m, c in [(240, "체인 0 · /api/**", "ok"), (330, "체인 1 · 그 외 모두", "aux")]:
    S.box(290, y, 466, 76, "", None, "aux")
    if c == "ok":
        S.box(290, y, 466, 76, "", None, "ok", on=(3, 4))
    S.text(304, y + 20, m, 13, "ink", "start", True)
    for k, n in enumerate(["헤더", "CSRF", "인증", "인가"]):
        S.box(304 + k * 112, y + 30, 98, 36, n, None, "ink", size=13)
        if c == "ok":
            S.box(304 + k * 112, y + 30, 98, 36, n + " ✓", None, "ok", on=(4, 5), size=13)
S.dot([(10, 136), (114, 136), (194, 136)], 1, "flow", "GET /api/menus", start=0.1, end=0.85)
S.dot([(264, 166), (200, 240)], 2, "flow", "부탁해요", start=0.1, end=0.7)
S.dot([(234, 278), (300, 262)], 3, "ok", "여기!", start=0.35, end=0.8)
S.dot([(300, 288), (353, 288), (465, 288), (577, 288), (689, 288)], 4, "flow", "요청", start=0.05, end=0.92)
S.dot([(689, 288), (460, 166), (460, 136), (650, 136)], 5, "flow", "요청", start=0.05, end=0.85)
S.dot([(139, 316), (139, 350)], 6, "warn", "지우기", start=0.15, end=0.6)
