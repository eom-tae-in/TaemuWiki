"""01번 컴퓨터 과학 기초의 그림. 실행 결과는 labs/01의 .out 파일에서 옮겨 적었어요."""
from kit import Fig, pairs, seq


def cells(f, x, y, texts, w=36, h=36, tone="main", tones=None, size=15):
    """글자 칸을 한 줄로 놓아요"""
    for i, t in enumerate(texts): f.box(x + i * w, y, w, h, t, tone=(tones or {}).get(i, tone), size=size, code=True)


# ---- 대표 그림 ----
f = Fig("같은 0과 1인데 읽는 약속이 다르면 뜻도 달라요", 344, "01000010을 정수로 읽으면 66, 글자로 읽으면 B이고, 비17의 바이트를 UTF-8과 ISO-8859-1로 읽으면 다른 글자가 되는 그림")
for y, bits, a, b, c, d in ((66, "0100 0010", "정수로 읽기", "66", "글자로 읽기", "B"), (178, "eb b9 84 31 37", "맞는 약속으로 읽기", "비17", "다른 약속으로 읽기", "ë¹17 (깨짐)")):
    bad = "깨짐" in d
    f.box(24, y + 22, 190, 48, bits, tone="rest", code=True, size=16)
    for k, (n, v) in enumerate(((a, b), (c, d))):
        yy = y + k * 50; tone = "bad" if bad and k else "good"
        f.arrow(214, y + 46, 262, yy + 21, tone=tone); f.box(262, yy, 210, 42, n, tone="plain", size=14); f.arrow(472, yy + 21, 508, yy + 21, tone=tone); f.box(508, yy, 188, 42, v, tone=tone)
f.note("깨져 보여도 바이트는 멀쩡할 수 있어요. 읽는 약속부터 확인해요.")
f.put("01_같은_비트_다른_약속")

# ---- 01 두 단계 ----
f = Fig("칸이 넓으면 신호가 조금 흔들려도 틀리지 않아요", 318, "전압을 열 단계로 나누면 3.4볼트가 3인지 4인지 헷갈리지만 두 단계로 나누면 헷갈리지 않는 비교")
for x, n, title in ((24, 10, "열 단계로 나누기"), (380, 2, "두 단계로 나누기")):
    f.text(x, 76, title, 15, "bad" if n == 10 else "good", True); h = 190 / n
    for i in range(n): f.box(x, 90 + i * h, 120, h, str(n - 1 - i) if n == 10 else ("1 (높음)" if i == 0 else "0 (낮음)"), tone="plain" if n == 10 else ("main" if i == 0 else "rest"), size=13 if n == 10 else 15)
f.arrow(260, 206, 148, 206, tone="bad"); f.text(168, 194, "3.4볼트 도착", 14, "bad", True); f.text(168, 230, "3일까, 4일까?", 14, "bad")
f.arrow(616, 232, 504, 232, tone="good"); f.text(524, 220, "조금 흔들린 신호", 14, "good", True); f.text(524, 254, "그래도 0", 14, "good")
f.end(280)
f.put("01_두_단계로_나눈_이유")

# ---- 03 두 배씩 ----
f = Fig("칸을 하나 늘릴 때마다 두 배가 돼요", 322, "비트 한 칸은 2가지, 두 칸은 4가지, 세 칸은 8가지, 여덟 칸은 256가지를 구분하는 그림")
for i, (n, v, t) in enumerate(((1, "2가지", "main"), (2, "4가지", "main"), (3, "8가지", "main"), (8, "256가지", "good"))):
    y = 66 + i * 48
    for k in range(n): f.box(24 + k * 36, y, 32, 36, "0/1", tone=t, size=13, code=True)
    f.text(330, y + 24, f"칸 {n}개", 15, "plain"); f.arrow(396, y + 18, 450, y + 18, tone=t); f.text(466, y + 24, v, 17, t, True)
    if n == 8: f.text(560, y + 24, "바이트 하나", 14, "good")
f.end(f.h - 74)
f.put("01_칸이_늘면_두_배")

# ---- 03-2 진법 ----
f = Fig("0100 0010, 0x42, 66은 같은 수예요", 354, "2진수 여덟 자리를 네 자리씩 묶어 16진수 두 글자로 바꾸고 10진수 66으로 읽는 과정")
bits = "01000010"; vals = [128, 64, 32, 16, 8, 4, 2, 1]
for i, b in enumerate(bits):
    x = 170 + i * 58 + (24 if i > 3 else 0); on = b == "1"
    f.text(x + 25, 78, str(vals[i]), 13, "good" if on else "rest", on, "middle"); f.box(x, 86, 50, 40, b, tone="good" if on else "rest", code=True, size=17)
f.text(24, 78, "자릿값", 14, "rest"); f.text(24, 112, "2진수", 15, "plain", True)
for x, h, s in ((170, "4", "0100"), (426, "2", "0010")): f.line(x, 136, x + 224, 136, "plan"); f.arrow(x + 112, 136, x + 112, 164, tone="plan"); f.box(x + 62, 164, 100, 42, h, tone="plan", code=True, size=17)
f.text(24, 190, "16진수", 15, "plain", True); f.text(24, 250, "10진수", 15, "plain", True)
f.box(232, 226, 100, 42, "4 × 16", tone="main"); f.text(366, 253, "+", 18, "main", True); f.box(488, 226, 100, 42, "2", tone="main"); f.text(606, 253, "= 66", 17, "main", True)
f.end(272)
f.put("01_네_자리씩_묶기")

pairs("01_순서가_있는_그리고", "수학의 '그리고'에는 순서가 없지만 코드에는 있어요", "user가 null일 때 검사를 먼저 하면 거짓이 되고 나중에 하면 NullPointerException으로 멈추는 비교",
      [("", "빈 값인지 먼저", "[[user != null]] && user.isActive()", "거짓\n뒤는 계산 안 함", "good"), ("", "빈 값인지 나중에", "user.isActive() && [[user != null]]", "멈춤\nNullPointerException", "bad")],
      "", ("user가 null일 때", "코드", "결과"), (140, 330, 160))

# ---- 03-4 함수 ----
f = Fig("자전거를 넣으면 살아 있는 승인이 많아야 하나 나와야 해요", 330, "자전거마다 승인이 하나씩 이어진 정상 그림과 B17에 승인 둘이 이어진 망가진 그림")
for x, title, tone, links in ((24, "지켜진 규칙 (함수)", "good", [(0, 0)]), (372, "깨진 규칙", "bad", [(0, 0), (0, 1)])):
    f.panel(x, 60, 324, 206, title, tone)
    for i, b in enumerate(("(A, B17)", "(A, B18)")): f.box(x + 16, 104 + i * 76, 112, 48, b, tone="main")
    for i, r in enumerate(("승인 R1", "승인 R2")):
        used = any(j == i for _, j in links); 
        if used or tone == "good" and i == 1: f.box(x + 196, 104 + i * 76, 112, 48, r if used else "없음", tone=tone if used else "rest", dashed=not used)
    for a, b in links: f.arrow(x + 128, 128 + a * 76, x + 196, 128 + b * 76, tone=tone)
f.end(f.h - 74)
f.put("01_하나에_하나만")

# ---- 04 첫 화면 ----
pairs("01_넣은_값과_나온_값", "넣은 값이 그대로 나오지 않는 네 가지 (실행 결과)", "정수 최댓값에 1을 더하면 음수, 0.1은 근삿값, 비17의 길이는 3이고 바이트는 5, 바이트 순서를 거꾸로 읽으면 음수가 되는 네 줄",
      [("", "끝을 넘기기", "Integer.MAX_VALUE [[+ 1]]", "-2147483648", "bad"),
       ("", "소수를 담기", "new BigDecimal([[0.1]])", "0.10000000000000\n00055511…", "bad"),
       ("", "글자를 세기", '"비17".[[length()]]\n"비17".getBytes(StandardCharsets.UTF_8)…', "3\n바이트로는 5", "shared"),
       ("", "바이트를\n거꾸로 읽기", "…putInt(8080).array();\n…order([[ByteOrder.LITTLE_ENDIAN]]);", "-1877016576", "bad")],
      "오류는 한 번도 나지 않았어요. 조용히 다른 값이 돼요.", ("한 일", "코드", "나온 값"), (116, 344, 170))

# ---- 04-1 2의 보수 ----
f = Fig("맨 왼쪽 칸만 음수로 쳐요", 322, "8비트에서 맨 왼쪽 자리의 값이 -128이라 11111011은 -5, 01111111은 127, 10000000은 -128인 그림")
names = ["-128", "64", "32", "16", "8", "4", "2", "1"]
for i, n in enumerate(names): f.text(116 + i * 54 + 24, 74, n, 14, "bad" if i == 0 else "rest", i == 0, "middle")
for r, (b, v, t) in enumerate((("00000101", "5", "main"), ("11111011", "-5", "bad"), ("01111111", "127", "main"), ("10000000", "-128", "bad"))):
    y = 84 + r * 44
    for i, c in enumerate(b): f.box(116 + i * 54, y, 48, 36, c, tone=("bad" if i == 0 else "main") if c == "1" else "rest", code=True)
    f.arrow(554, y + 18, 590, y + 18, tone=t); f.text(604, y + 24, v, 17, t, True)
f.text(24, 74, "자릿값", 14, "rest")
f.end(f.h - 74)
f.put("01_맨_왼쪽만_음수")

# ---- 04-2 눈금 ----
f = Fig("double은 눈금이 있는 자예요. 눈금 사이의 값은 가까운 눈금으로 가요", 350, "0.1은 double 눈금 사이에 있어 조금 큰 값으로 저장되고, 2의 53승을 넘으면 눈금이 2씩 벌어져 1을 더한 수를 담지 못하는 그림")
f.text(24, 78, "0.1 근처", 15, "plain", True); f.line(120, 124, 690, 124, "rest")
for x in (170, 400, 630): f.line(x, 114, x, 134, "main", width=3)
f.shapes.append('<circle cx="308" cy="124" r="6" fill="#C92A2A"/>'); f.text(300, 108, "진짜 0.1", 14, "bad", True, "middle"); f.arrow(314, 146, 396, 146, tone="bad"); f.text(410, 158, "0.1000000000000000055… 로 저장", 14, "main", True)
f.text(24, 198, "2⁵³ 근처", 15, "plain", True); f.line(120, 244, 690, 244, "rest")
for x, t in ((170, "9007199254740992"), (630, "9007199254740994")): f.line(x, 234, x, 254, "main", width=3); f.text(x + (20 if x < 200 else -20), 276, t, 14, "main", True, "middle", code=True)
f.shapes.append('<circle cx="400" cy="244" r="6" fill="#C92A2A"/>'); f.text(400, 226, "1을 더한 수: 놓을 눈금이 없음", 14, "bad", True, "middle")
f.end(278)
f.put("01_눈금이_있는_자")

# ---- 04-3 번호와 바이트 ----
f = Fig("글자에 번호를 붙이고, 번호를 바이트로 적어요", 380, "글자 비의 번호 U+BE44를 16비트로 펼친 뒤 4비트 6비트 6비트로 잘라 세 바이트 eb b9 84에 담는 과정")
f.box(24, 66, 100, 50, "비", sub="글자", tone="rest"); f.arrow(124, 91, 250, 91, tone="plan"); f.text(187, 82, "Unicode", 14, "plan", True, "middle"); f.text(187, 110, "번호 붙이기", 13, "rest", anchor="middle")
f.box(250, 66, 150, 50, "U+BE44", sub="코드 포인트", tone="plan"); f.arrow(400, 91, 526, 91, tone="main"); f.text(463, 82, "UTF-8", 14, "main", True, "middle"); f.text(463, 110, "바이트로 적기", 13, "rest", anchor="middle"); f.box(526, 66, 170, 50, "eb b9 84", sub="3바이트", tone="main", code=True)
f.text(24, 164, "번호를 셋으로 자르면", 14, "rest")
for x, w, t in ((200, 90, "1011"), (370, 120, "111001"), (556, 120, "000100")): f.box(x, 144, w, 34, t, tone="plan", code=True); f.arrow(x + w / 2 + (26 if w < 100 else 16), 178, x + w / 2 + (26 if w < 100 else 16), 212, tone="plan")
f.text(24, 236, "앞에 표시를 붙여", 14, "rest"); f.text(24, 256, "세 바이트에 담아요", 14, "rest")
for x, head, body, hx in ((176, "1110", "1011", "eb"), (348, "10", "111001", "b9"), (532, "10", "000100", "84")):
    w1 = 58 if len(head) > 2 else 36; w2 = 164 - w1 if len(head) < 3 else 90
    f.box(x, 212, w1, 40, head, tone="shared", code=True); f.box(x + w1, 212, min(w2, 116), 40, body, tone="plan", code=True); f.text(x + (w1 + min(w2, 116)) / 2, 276, hx, 16, "main", True, "middle", code=True)
f.text(176, 204, "세 바이트짜리", 13, "shared"); f.text(348, 204, "이어짐", 13, "shared"); f.text(532, 204, "이어짐", 13, "shared")
f.end(306)
f.put("01_번호와_적는_방법")

# ---- 04-4 엔디언 ----
f = Fig("흩어진 객체를 한 줄로 세울 때 순서를 약속해요", 336, "메모리의 객체를 바이트 한 줄로 바꾸고, 8080을 큰 자리부터 또는 작은 자리부터 놓는 두 순서를 비교한 그림")
f.panel(24, 60, 210, 206, "메모리의 객체", "rest"); f.box(40, 100, 90, 44, "대여", tone="main"); f.box(130, 176, 90, 44, "자전거", tone="main"); f.arrow(96, 144, 150, 176, tone="main"); f.text(40, 250, "서로를 가리켜요", 13, "rest")
f.arrow(234, 160, 290, 160, tone="plan"); f.text(262, 146, "직렬화", 13, "plan", True, "middle")
f.text(306, 84, "정수 8080을 놓는 두 순서", 14, "rest")
for y, n, bs, t in ((98, "큰 자리부터 (네트워크)", ["00", "00", "1f", "90"], "good"), (186, "작은 자리부터 (PC의 메모리)", ["90", "1f", "00", "00"], "main")):
    f.text(306, y + 16, n, 15, t, True)
    for i, b in enumerate(bs): f.box(306 + i * 62, y + 26, 56, 40, b, tone=t if b != "00" else "rest", code=True)
f.text(566, 148, "거꾸로 읽으면", 13, "bad"); f.text(566, 170, "-1877016576", 15, "bad", True)
f.note("한 바이트 안의 비트가 아니라 바이트의 순서예요.", y=282)
f.put("01_한_줄로_세우는_순서")

# ---- 04-5 같은 순간 ----
f = Fig("같은 순간인데 시계는 셋 다 달라요 (실행 결과)", 322, "epoch 1797985800초라는 한 순간이 UTC 12월 23일 0시 30분, 서울 9시 30분, 뉴욕 12월 22일 19시 30분으로 보이는 그림")
f.box(24, 122, 190, 70, "1797985800", sub="1970년부터 센 초\n저장하는 값", tone="good")
for i, (n, t, z) in enumerate((("UTC", "12월 23일 00:30", "main"), ("서울", "12월 23일 09:30", "main"), ("뉴욕", "12월 22일 19:30", "shared"))):
    y = 70 + i * 62; f.arrow(214, 157, 330, y + 24, tone=z); f.box(330, y, 110, 48, n, tone="plain"); f.box(440, y, 256, 48, t, tone=z)
f.text(272, 258, "시간대 적용", 13, "rest", anchor="middle")
f.end(260)
f.put("01_같은_순간_다른_시계")

# ---- 05 첫 화면: 잘린 본문 ----
f = Fig("17글자라고 17을 적으면 끝의 두 바이트를 잃어요", 330, "자전거 번호가 비17인 본문은 19바이트인데 길이를 17로 적어 마지막 따옴표와 중괄호가 잘리는 그림")
chars = ["{", '"', "b", "i", "k", "e", "_", "i", "d", '"', ":", '"', "비", "", "", "1", "7", '"', "}"]; w = 35
for i, c in enumerate(chars):
    x = 24 + i * w; lost = i > 16; ko = 12 <= i <= 14
    if not (13 <= i <= 14): f.box(x, 84, w * 3 if c == "비" else w, 44, c, tone="bad" if lost else "shared" if ko else "main", code=True, dashed=lost)
    f.text(x + w / 2, 150, str(i + 1), 13, "bad" if lost else "rest", False, "middle")
f.text(24 + 12 * w + 52, 74, "3바이트", 14, "shared", True, "middle")
f.line(24 + 17 * w, 62, 24 + 17 * w, 212, "bad", True); f.text(24 + 17 * w - 10, 194, "Content-Length: 17", 15, "bad", True, "end", code=True); f.text(24, 194, "받는 쪽은 여기까지만 읽어요", 14, "plain")
f.box(24, 214, 420, 40, '{"bike_id":"비17', tone="bad", code=True); f.text(460, 240, "JSON이 끝나지 않아요", 14, "bad", True)
f.end(260)
f.put("01_잘린_두_바이트")

pairs("01_곱하기_전에_넓히기", "30일을 밀리초로: 곱하기 전에 넓혀야 해요 (실행 결과)", "int끼리 곱하면 음수가 되고, long에 담아도 늦고, 1000L로 곱하거나 Duration을 쓰면 맞는 값이 나오는 네 줄",
      [("", "int끼리 곱하기", "[[seconds * 1000]]", "-1,702,967,296", "bad"), ("", "담을 때만 넓히기", "[[long]] millis = seconds * 1000;", "-1,702,967,296\n이미 늦었어요", "bad"), ("", "곱하기 전에\n넓히기", "seconds * [[1000L]]", "2,592,000,000", "good"), ("", "단위를 아는\n타입에 맡기기", "[[Duration.ofDays(30)]].toMillis()", "2,592,000,000", "good")],
      "", ("방법", "코드 (seconds는 int)", "나온 값"), (140, 330, 156))

# ---- 05-3 0.1+0.2 ----
f = Fig("덧셈이 틀린 게 아니라 처음부터 조금 다른 값이었어요", 330, "0.1과 0.2가 조금 큰 값으로 저장되고 합은 다시 반올림돼 0.3으로 저장된 값과 다른 과정")
for i, (a, b, c, t) in enumerate((("0.1을 저장", "0.1000000000000000055…", "조금 큼", "shared"), ("0.2를 저장", "0.2000000000000000111…", "조금 큼", "shared"), ("더하고 반올림", "0.3000000000000000444…", "더 큼", "bad"), ("0.3을 저장", "0.2999999999999999888…", "조금 작음", "main"))):
    y = 62 + i * 50; f.box(24, y, 150, 40, a, tone="plain", size=14); f.arrow(174, y + 20, 206, y + 20, tone=t); f.box(206, y, 330, 40, b, tone=t, code=True); f.text(552, y + 25, c, 14, t, True)
f.line(660, 182, 660, 232, "bad"); f.line(646, 182, 660, 182, "bad"); f.line(646, 232, 660, 232, "bad"); f.text(690, 212, "≠", 22, "bad", True, "middle")
f.end(258)
f.put("01_처음부터_다른_값")

# ---- 05-4 진리표 ----
f = Fig("괄호 하나를 빠뜨렸더니 여덟 경우 중 넷이 틀렸어요 (실행 결과)", 430, "로그인 지역허용 사용가능의 여덟 경우에서 잘못된 식이 네 경우에 거절할 요청을 승인하는 진리표")
f.box(24, 56, 320, 40, "login && region && available", tone="good", code=True, size=13); f.box(376, 56, 320, 40, "login && region || available", tone="bad", code=True, size=13)
O, X = "○", "–"; rows = [("로그인", "지역 허용", "사용 가능", "맞는 식", "잘못된 식")]
for l in (1, 0):
    for r in (1, 0):
        for a in (1, 0):
            good, wrong = l and r and a, (l and r) or a
            rows.append((O if l else X, O if r else X, O if a else X, ("승인", "good") if good else ("거절", "rest"), ("승인", "good" if good else "bad") if wrong else ("거절", "rest")))
f.table(24, 108, [120, 120, 120, 156, 156], rows, h=28)
f.end(360)
f.put("01_여덟_경우_진리표")

# ---- 06 첫 화면 ----
f = Fig("천 번 돌려 봐도 본 것은 200분의 1이에요", 322, "두 스레드가 열 단계씩 섞이는 순서 184,756가지 가운데 천 번의 시험이 차지하는 작은 부분")
f.box(24, 66, 672, 130, "", tone="rest"); f.box(24, 66, 6, 130, "", tone="bad")
f.text(44, 96, "천 번의 시험 (많아야 1,000가지)", 15, "bad", True); f.text(360, 146, "두 스레드가 10단계씩 섞이는 순서 184,756가지", 16, "plain", True, "middle"); f.text(360, 172, "버그는 이 안의 어느 순서에 숨어 있을 수 있어요", 14, "rest", anchor="middle")
for i, (a, b) in enumerate((("3단계씩", "20가지"), ("10단계씩", "184,756가지"))): f.text(24 + i * 250, 234, a, 14, "rest"); f.text(100 + i * 250, 234, b, 16, "plain", True)
f.end(244)
f.put("01_천_번과_십팔만_가지")

# ---- 06-1 도미노 ----
f = Fig("바뀔 때마다 1씩 커진다는 규칙이 깨지면 버전도 틀려요", 322, "버전이 바뀔 때마다 1씩 커지면 7 8 9 10으로 이어지지만 두 요청이 같은 7을 읽으면 두 번 바뀌고도 8인 그림")
f.text(24, 80, "규칙이 지켜질 때", 15, "good", True)
for i in range(4):
    f.box(24 + i * 176, 94, 110, 46, f"버전 {7 + i}", sub=f"{i}번 바뀜", tone="good")
    if i < 3: f.arrow(134 + i * 176, 117, 200 + i * 176, 117, "+1", tone="good")
f.text(24, 178, "두 요청이 같은 7을 읽을 때", 15, "bad", True); f.box(24, 208, 110, 46, "버전 7", tone="rest")
f.arrow(134, 222, 260, 206, tone="bad"); f.arrow(134, 240, 260, 252, tone="bad"); f.text(268, 210, "요청 1: 7을 읽고 8을 씀", 14, "bad"); f.text(268, 257, "요청 2: 7을 읽고 8을 씀", 14, "bad"); f.arrow(452, 206, 552, 224, tone="bad"); f.arrow(452, 252, 552, 238, tone="bad"); f.box(552, 208, 144, 46, "버전 8", sub="두 번 바뀌었는데", tone="bad")
f.end(258)
f.put("01_이어지는_버전")

# ---- 06-2 반씩 ----
f = Fig("백만 대도 반씩 줄이면 스무 번이면 하나가 남아요", 322, "1000000에서 반씩 줄여 20번 만에 1이 되는 막대 그림")
v = 1000000; import math
for i in range(21):
    n = math.ceil(v / 2 ** i); hgt = 8 + 150 * math.log2(max(n, 1)) / 20; f.shapes.append(f'<rect x="{26 + i * 32}" y="{226 - hgt:.0f}" width="24" height="{hgt:.0f}" rx="3" fill="{"#2B8A3E" if i == 20 else "#8DB4F5"}"/>')
    if i % 5 == 0: f.text(38 + i * 32, 246, f"{i}번", 13, "rest", anchor="middle")
f.text(60, 70, "1,000,000대", 15, "main", True); f.text(200, 100, "31,250대", 14, "main"); f.text(360, 136, "977대", 14, "main"); f.text(520, 172, "31대", 14, "main"); f.text(684, 200, "1대", 15, "good", True, "end")
f.text(690, 70, "막대 한 칸은 두 배 차이예요", 13, "rest", anchor="end")
f.end(248)
f.put("01_반씩_스무_번")

# ---- 06-3 조건부 ----
f = Fig("답이 없는 100건 가운데 80건은 이미 성공했어요 (가정한 숫자)", 330, "요청 10000건 중 응답 없는 100건을 점으로 펼쳐 80건은 커밋됨 20건은 커밋 안 됨으로 나눈 그림")
f.box(24, 70, 170, 60, "요청 10,000건", sub="커밋됨 99.8%", tone="rest"); f.arrow(194, 100, 262, 100, tone="shared"); f.text(228, 88, "답 없음만", 13, "shared", True, "middle")
for i in range(100):
    c, r = i % 20, i // 20; f.shapes.append(f'<rect x="{264 + c * 21.6:.1f}" y="{70 + r * 24}" width="17" height="19" rx="3" fill="{"#2B8A3E" if i < 80 else "#C92A2A"}"/>')
f.text(264, 212, "커밋됨 80건", 15, "good", True); f.text(696, 212, "커밋 안 됨 20건", 15, "bad", True, "end")
f.text(24, 252, "답이 없을 때 커밋됐을 확률: 80%", 15, "good", True); f.text(374, 252, "커밋됐을 때 답이 없을 확률: 약 0.8%", 15, "rest", True)
f.end(256)
f.put("01_답이_없는_백_건")

# ---- 06-4 두 서버 ----
f = Fig("평균은 둘 다 80ms인데 한쪽은 네 명이 1초를 기다려요", 340, "서버 가는 100건 모두 80ms이고 서버 나는 96건이 42ms 4건이 992ms인 점 그림")
for x, n, t in ((24, "서버 가", "모두 80ms"), (376, "서버 나", "96건은 42ms, 4건은 992ms")):
    f.panel(x, 60, 320, 214, n, "main" if "가" in n else "bad"); f.text(x + 304, 84, t, 13, "rest", anchor="end")
    for i in range(100):
        slow = "나" in n and i >= 96; f.shapes.append(f'<circle cx="{x + 30 + i % 20 * 13.7:.1f}" cy="{108 + i // 20 * 18}" r="5" fill="{"#C92A2A" if slow else "#8DB4F5"}"/>')
    f.text(x + 16, 222, "평균", 13, "rest"); f.text(x + 60, 222, "80ms", 17, "plain", True); f.text(x + 150, 222, "p99", 13, "rest"); f.text(x + 190, 222, "80ms" if "가" in n else "992ms", 17, "main" if "가" in n else "bad", True)
    f.text(x + 16, 254, "p95", 13, "rest"); f.text(x + 60, 254, "80ms" if "가" in n else "42ms", 17, "plain", True)
f.end(f.h - 74)
f.put("01_평균이_숨긴_네_명")

# ---- 08 실습 ----
pairs("01_바이트를_읽는_약속", "바이트는 그대로, 읽는 약속만 바꿨어요 (실행 결과)", "비17의 바이트를 UTF-8로 세고, 다른 약속으로 읽고, 앞의 두 바이트만 읽은 결과",
      [("", "바이트로 펼치기", '"비17".[[getBytes]](StandardCharsets.UTF_8)', "eb b9 84 31 37", "good"), ("", "다른 약속으로\n읽기", "new String(utf8, [[StandardCharsets.ISO_8859_1]])", "ë¹17\n되돌릴 수 있음", "shared"), ("", "앞의 두\n바이트만 읽기", "new String(utf8, [[0, 2]], …)", "�\n저장하면 못 되돌림", "bad"), ("", "두 가지 é\n비교하기", 'String nfc = "\\u00e9", nfd = "e\\u0301";\n…[[nfc.equals(nfd)]]', "false\n화면은 똑같음", "bad")],
      "", ("한 일", "코드", "결과"), (120, 382, 138))
pairs("01_돈을_담는_그릇", "같은 돈을 담아도 남는 값이 달라요 (실행 결과)", "0.1을 천 번 더한 double과 BigDecimal, 1000원을 셋이 나눈 결과, 2.5의 두 가지 반올림",
      [("", "0.1을 천 번\n더하기", "d [[+= 0.1]];", "99.9999999999986", "bad"), ("", "BigDecimal로\n곱하기", 'new BigDecimal([["0.1"]]).multiply(\n  new BigDecimal(1000))', "100.0", "good"), ("", "셋이 나누기", "won / 3\nwon [[% 3]]", "333원\n남는 돈 1원", "shared"), ("", "2.5를 반올림", '….setScale(0, [[RoundingMode.HALF_UP]])\n….setScale(0, [[RoundingMode.HALF_EVEN]])', "3\n2", "shared")],
      "", ("한 일", "코드", "결과"), (130, 316, 180))
f = Fig("p95끼리 평균 내면 없는 숫자가 나와요 (실행 결과)", 300, "바쁜 서버 p95 50ms, 아픈 서버 p95 500ms, 둘의 평균 275ms, 전체의 실제 p95 500ms인 막대")
f.bars(24, 66, [("바쁜 서버 (900건)", 50, "main", "50ms"), ("아픈 서버 (100건)", 500, "bad", "500ms"), ("둘의 평균", 275, "rest", "275ms (아무 뜻이 없음)"), ("전체 1,000건의 p95", 500, "good", "500ms")], 0.62, label=160)
f.end(216)
f.put("01_백분위의_평균")
f = Fig("하루가 23시간인 날이 있어요 (실행 결과)", 270, "뉴욕의 2026년 3월 7일은 24시간, 3월 8일은 23시간, 11월 1일은 25시간인 막대")
f.bars(24, 66, [("뉴욕 3월 7일", 24, "main", "24시간"), ("뉴욕 3월 8일", 23, "bad", "23시간. 02:30이 없는 날"), ("뉴욕 11월 1일", 25, "shared", "25시간")], 13, label=130)
f.end(180)
f.put("01_스물세_시간인_날")
