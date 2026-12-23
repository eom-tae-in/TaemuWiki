from anim import Scene

S = Scene(
    "인가 거부가 로그인 안내나 403으로 번역되는 과정",
    "인가 필터가 거부하면 예외가 필터를 거슬러 올라가 예외 번역 필터에 걸린다. 지금 사용자가 익명이면 로그인부터 하도록 안내하고, 로그인한 사용자면 403으로 답한다. "
    "이미 응답이 나가기 시작했다면 번역할 수 없다.",
    [(2.8, "① 인가 필터가 '안 돼요' 하고 예외를 던져요"),
     (3.0, "② 예외 번역 필터가 돌아오는 길에 받아요. 보안 예외만요"),
     (3.4, "③ 지금 누구죠? 익명이면 로그인부터, 로그인했으면 403"),
     (3.8, "④ 로그인 안내: 컨텍스트 비우기 → 원래 주소 기억 → 302 또는 401"),
     (3.4, "⑤ 응답이 이미 나가기 시작했다면 고칠 수 없어요")],
    h=500, head="거부를 친절하게 번역해요")

S.box(24, 100, 130, 66, "손님", None, "ink", size=16)
S.box(230, 90, 220, 86, "ExceptionTranslation\nFilter", "try { … } catch", "aux", size=14)
S.box(230, 90, 220, 86, "ExceptionTranslation\nFilter", "보안 예외네요!", "warn", on=(2, 3), size=14)
S.box(230, 90, 220, 86, "ExceptionTranslation\nFilter", "이미 늦었어요", "bad", on=(5, 5), size=14)
S.box(550, 90, 226, 86, "AuthorizationFilter\n@PreAuthorize", "규칙 확인", "aux", size=14)
S.box(550, 90, 226, 86, "AuthorizationFilter\n@PreAuthorize", "거부!", "bad", on=(1, 1), size=14)
S.arrow(450, 118, 550, 118, "aux")
S.box(250, 214, 180, 58, "지금 사용자는?", None, "aux", on=(1, 2), size=15)
S.box(250, 214, 180, 58, "지금 사용자는?", None, "flow", on=(3, 5), size=15)
S.arrow(250, 250, 180, 300, "aux"); S.arrow(430, 250, 560, 300, "aux")
S.text(150, 272, "익명 · remember-me", 13, "warn", bold=True); S.text(566, 272, "정식 로그인", 13, "bad", bold=True)
S.panel(24, 296, 440, 122, "인증 시작")
B = [("비우기", "SecurityContext"), ("기억하기", "/orders"), ("안내하기", "302 /login · 401")]
for k, (n, s) in enumerate(B):
    S.box(40 + k * 138, 334, 128, 64, n, s, "aux", size=14)
    S.box(40 + k * 138, 334, 128, 64, n, s, "warn", on=(4, 4), size=14)
    if k:
        S.arrow(30 + k * 138, 366, 40 + k * 138, 366, "aux")
S.box(500, 304, 276, 100, "AccessDeniedHandler", "403 권한이 없어요", "aux", size=15)
S.box(500, 304, 276, 100, "AccessDeniedHandler", "403 권한이 없어요", "bad", on=(3, 3), size=15)
S.box(24, 184, 130, 60, "이미 반쯤 받은 응답", "200 …", "bad", on=(5, 5), size=12)
S.dot([(663, 70), (663, 100)], 1, "bad", "/orders", start=0.05, end=0.3)
S.dot([(550, 150), (450, 150)], 1, "bad", "AccessDenied", start=0.45, end=0.92)
S.dot([(340, 176), (340, 225)], 2, "warn", "AccessDenied", start=0.3, end=0.8)
S.dot([(270, 243), (170, 325)], 3, "warn", "익명", start=0.05, end=0.45)
S.dot([(410, 243), (620, 325)], 3, "bad", "태인 (손님)", start=0.52, end=0.92)
S.dot([(104, 350), (242, 350), (380, 350)], 4, "flow", None, start=0.02, end=0.55)
S.dot([(380, 334), (240, 280), (89, 166)], 4, "warn", "302 /login", start=0.6, end=0.95)
S.dot([(230, 133), (185, 133)], 5, "bad", "ServletException", start=0.2, end=0.7)
