from anim import Scene

S = Scene(
    "요청 주소를 규칙 목록과 위에서부터 맞춰 보는 과정",
    "인가 필터가 판정관에게 묻는다. 판정관은 규칙을 위에서부터 대조해 처음 맞는 규칙 하나에게만 판정을 맡긴다. 민지의 주문을 태인이 보려 하면 세 번째 규칙에서 거부된다. "
    "끝까지 맞는 규칙이 없으면 거부가 기본이다.",
    [(2.8, "① 태인이 민지의 주문을 보려 해요. 인가 필터가 물어요"),
     (3.6, "② 규칙을 위에서부터 하나씩 대조해요"),
     (3.2, "③ 처음 맞은 규칙이 판정해요. memberId는 minji, 나는 taein"),
     (3.0, "④ 아래 규칙은 보지 않아요. 끝까지 없으면 기본은 거부!"),
     (3.2, "⑤ 거부는 예외가 되어 403으로 나가요. 익명이었다면 401")],
    h=490, head="처음 맞는 규칙이 결정해요")

S.box(24, 90, 230, 66, "GET /members/minji/orders", "사용자: taein", "ink", size=13, mono=True)
S.box(24, 200, 230, 74, "AuthorizationFilter", None, "aux", size=15)
S.box(24, 200, 230, 74, "AuthorizationFilter", "들어가도 되나요?", "flow", on=(1, 1), size=15)
S.box(24, 200, 230, 74, "AuthorizationFilter", "AuthorizationDenied", "bad", on=(5, 5), size=15)
S.box(24, 326, 230, 74, "응답", None, "aux", on=(1, 4), size=15, dash=True)
S.box(24, 326, 230, 74, "403 Forbidden", "익명이면 401", "bad", on=(5, 5), size=17)
S.panel(310, 74, 466, 340, "규칙 목록 (위에서부터)")
R = [("/admin/**", "hasRole(ADMIN)"), ("GET /menus/**", "permitAll"), ("/members/{memberId}/**", "본인만"), ("/orders/**", "authenticated"), ("그 밖의 모두", "denyAll")]
for k, (p, a) in enumerate(R):
    y = 106 + k * 60
    S.box(326, y, 280, 48, p, a, "aux", size=14, mono=True)
    if k < 2:
        S.box(618, y, 142, 48, "아니오", None, "aux", on=(2, 5), size=14)
    elif k == 2:
        S.box(326, y, 280, 48, p, a, "ok", on=(2, 2), size=14, mono=True)
        S.box(618, y, 142, 48, "맞아요!", None, "ok", on=(2, 2), size=14)
        S.box(326, y, 280, 48, p, "minji ≠ taein", "bad", on=(3, 5), size=14, mono=True)
        S.box(618, y, 142, 48, "거부", None, "bad", on=(3, 5), size=15)
    else:
        S.box(618, y, 142, 48, "안 봐요", None, "aux", on=(4, 5), size=13, dash=True)
S.dot([(139, 156), (139, 210)], 1, "flow", "요청", start=0.05, end=0.4)
S.dot([(254, 237), (326, 130)], 1, "flow", "물어보기", start=0.5, end=0.92)
S.dot([(346, 130), (346, 190), (346, 250)], 2, "flow", None, start=0.05, end=0.8)
S.dot([(140, 100), (440, 235)], 3, "warn", "minji", start=0.05, end=0.55)
S.dot([(618, 250), (400, 270), (254, 240)], 5, "bad", "거부", start=0.02, end=0.42)
S.dot([(139, 274), (139, 340)], 5, "bad", "예외", start=0.5, end=0.88)
