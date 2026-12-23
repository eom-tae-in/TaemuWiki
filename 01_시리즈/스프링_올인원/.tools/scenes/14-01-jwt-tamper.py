from anim import Scene

S = Scene(
    "토큰 내용을 바꾸면 서명이 맞지 않아 들키는 과정",
    "JWT는 헤더, 내용, 서명 세 조각이다. 서명은 앞의 두 조각을 서버의 키로 계산한 값이다. 누군가 내용의 USER를 ADMIN으로 바꾸면, 서버가 다시 계산한 서명과 붙어 온 서명이 달라 거절된다.",
    [(2.8, "① 헤더: 어떤 방식과 어떤 키로 서명했는지 적어요"),
     (3.0, "② 내용: 누구이고 무슨 권한인지. 누구나 읽을 수 있어요"),
     (3.4, "③ 서명: 앞 두 조각을 서버의 비밀 키로 계산한 값이에요"),
     (4.6, "④ USER를 ADMIN으로 바꾸면? 다시 계산한 서명과 달라서 들켜요!")],
    h=490, head="바꾸면 서명이 안 맞아요")

S.box(24, 84, 236, 96, "Header", "alg: HS256 · kid: k1", "flow", on=(1, 4), size=16)
S.box(282, 84, 236, 96, "Payload", "아직 없음", "aux", on=(1, 1), size=16, dash=True)
S.box(282, 84, 236, 96, "Payload", "sub: taein · roles: [USER]", "ok", on=(2, 3), size=16)
S.box(282, 84, 236, 96, "Payload", "sub: taein · roles: [ADMIN]", "bad", on=(4, 4), size=16)
S.box(540, 84, 236, 96, "Signature", "아직 없음", "aux", on=(1, 2), size=16, dash=True)
S.box(540, 84, 236, 96, "Signature", "0lQMxow7…", "warn", on=(3, 4), size=16)
S.text(271, 140, ".", 26, bold=True); S.text(529, 140, ".", 26, bold=True)
S.box(24, 200, 236, 40, "eyJraWQi…", None, "aux", on=(1, 4), size=14, mono=True)
S.box(282, 200, 236, 40, "eyJzdWIi…VTRVIiXX0", None, "aux", on=(2, 3), size=14, mono=True)
S.box(282, 200, 236, 40, "eyJzdWIi…FETUlOIl19", None, "bad", on=(4, 4), size=14, mono=True)
S.text(142, 262, "Base64URL: 암호가 아니에요", 12, "aux", on=(1, 4))
S.box(282, 292, 236, 100, "서명 계산기", "HMAC-SHA256", "aux", size=16)
S.box(282, 292, 236, 100, "서명 계산기", "앞 두 조각 + 비밀 키", "warn", on=(3, 3), size=16)
S.box(282, 292, 236, 100, "다시 계산한 서명", "9fKq2Lw…", "warn", on=(4, 4), size=16)
S.box(24, 306, 200, 72, "🔑 비밀 키", "서버만 알아요", "ink", size=15)
S.box(576, 306, 200, 72, "검증", "아직", "aux", on=(1, 3), size=15, dash=True)
S.box(576, 306, 200, 72, "✕ 401", "Invalid signature", "bad", on=(4, 4), size=18)
S.dot([(142, 180), (142, 215)], 1, "flow", "인코딩", start=0.2, end=0.75)
S.dot([(400, 180), (400, 215)], 2, "ok", "인코딩", start=0.2, end=0.75)
S.dot([(142, 240), (330, 320)], 3, "flow", "Header", start=0.0, end=0.35)
S.dot([(400, 240), (400, 310)], 3, "ok", "Payload", start=0.0, end=0.35)
S.dot([(224, 342), (300, 342)], 3, "ink", "키", start=0.1, end=0.35)
S.dot([(518, 330), (658, 180)], 3, "warn", "서명", start=0.45, end=0.9)
S.dot([(400, 60), (400, 116)], 4, "bad", "ADMIN으로 바꾸기!", start=0.02, end=0.25)
S.dot([(400, 240), (400, 310)], 4, "bad", "바뀐 내용", start=0.32, end=0.52)
S.dot([(518, 342), (590, 342)], 4, "warn", "9fKq…", start=0.6, end=0.85)
S.dot([(658, 180), (658, 306)], 4, "warn", "0lQM…", start=0.6, end=0.85)
