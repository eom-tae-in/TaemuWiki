import math

from ai_fig import TONES, Fig

f = Fig("글자가 확률표가 되기까지 다섯 단계예요", "자전거 두 라는 글이 토큰, 번호, 벡터, 28층을 지나 다음 토큰의 확률이 되는 순서")
f.steps([
    ("글자", "\"자전거 두\"", "plain"),
    ("조각으로 잘라요", "자 | 전 | 거 | _두", "main"),
    ("조각마다 숫자 묶음을 붙여요", "4줄 x 2,048칸", "main"),
    ("앞의 정보를 섞고 바꿔요", "28층 되풀이", "plan"),
    ("다음에 올 조각의 확률표", "대 0.821   명 0.111   개 0.067", "good"),
], name_w=216, h=42, gap=12)
f.done("AI-02_한눈에_보기")

f = Fig("같은 뜻이어도 조각 수가 달라요", "자전거 두 대는 5조각, two bikes는 2조각, 500은 3조각")
for text, parts, count, tone in (("자전거 두 대", [("자", 25715), ("전", 65865), ("거", 92192), ("_두", 129419), ("_대", 60960)], "5조각", "main"),
                           ("two bikes", [("two", 19789), ("_bikes", 30453)], "2조각", "main"),
                           ("500", [("5", ""), ("0", ""), ("0", "")], "3조각", "shared")):
    f.text(24, f.y + 30, text, 15, "plain", True)
    for i, (a, b) in enumerate(parts):
        f.box(140 + i * 90, f.y, 82, 48, a, sub=str(b), tone=tone)
    f.text(696, f.y + 30, count, 15, tone, True, anchor="end")
    f.y += 60
f.done("AI-02_토큰화")

f = Fig("번호로 표의 한 줄을 꺼내요", "토큰 번호 25715로 임베딩 표에서 벡터 한 줄을 꺼내는 그림")
f.box(24, 122, 150, 56, "25715", sub="'자'의 번호", tone="main")
f.arrow(174, 150, 236, 150, tone="main")
f.box(236, 64, 236, 172, "", tone="plain")
f.text(250, 86, "임베딩 표", 14, "plain", True)
f.text(458, 86, "151,936줄", 13, "rest", anchor="end")
for i, (n, tone) in enumerate((("25714번 줄", "rest"), ("25715번 줄", "main"), ("25716번 줄", "rest"))):
    f.box(250, 98 + i * 42, 208, 34, n, tone=tone, size=14)
f.arrow(472, 157, 520, 157, tone="main")
f.box(520, 112, 176, 90, "벡터", sub="[0.012, -0.034,\n…, 0.008]\n숫자 2,048개", tone="good")
f.y = 248
f.done("AI-02_임베딩")

f = Fig("어디에 있든 두 칸 차이는 같은 각도예요", "3번째와 5번째, 103번째와 105번째 토큰의 바늘 각도 차이가 모두 20도")
for cx, a, b in ((190, 3, 5), (530, 103, 105)):
    f.shapes.append(f'<circle cx="{cx}" cy="150" r="78" fill="#FFFFFF" stroke="#D6D2C8" stroke-width="2"/>')
    for n, tone in ((a, "main"), (b, "shared")):
        r = math.radians(n * 10 - 90)
        f.arrow(cx, 150, cx + 68 * math.cos(r), 150 + 68 * math.sin(r), tone=tone)
        r2 = math.radians(n * 10 - 90)
        dy = 4 if n in (a, 105) else 14
        f.text(cx + 88 * math.cos(r2), 150 + 88 * math.sin(r2) + dy, f"{n}번째", 13, tone, True, anchor="start" if math.cos(r2) > 0 else "end")
    f.text(cx, 254, "두 바늘의 차이 20도", 14, "plain", True, anchor="middle")
f.y = 268
f.done("AI-02_위치_회전")

f = Fig("'두'는 앞의 토큰을 다른 비율로 참고해요", "두가 가람역 24.8%, 자전거 50.3%, 자기 자신 24.8%를 섞고 뒤의 대는 보지 않는 그림")
xs = [110, 277, 444, 611]
for x, (t, v, tone) in zip(xs, (("가람역", "0.248", "main"), ("자전거", "0.503", "main"), ("두", "0.248", "main"), ("대", "0", "rest"))):
    f.box(x - 62, 64, 124, 40, t, tone=tone, dashed=t == "대")
    if t != "대":
        f.shapes.append(f'<path d="M{x} 104L{444} 196" stroke="{TONES["main"][0]}" stroke-width="{float(v) * 16:.1f}" stroke-opacity=".55" fill="none"/>')
    else:
        f.line(x, 104, 500, 196, "bad", dashed=True)
f.text(166, 158, "0.248", 14, "main", True, anchor="end")
f.text(352, 132, "0.503", 14, "main", True, anchor="start")
f.text(454, 144, "0.248", 14, "main", True)
f.text(584, 158, "✕ 못 봐요", 13, "bad", True)
f.box(344, 196, 200, 46, "'두'의 새 벡터", sub="(0.745, 1.000)", tone="good")
f.y = 256
f.done("AI-02_어텐션")

f = Fig("점수를 매기고, 가리고, 비율로 바꿔서 섞어요", "토큰 네 개의 내적, 나눈 점수, 가린 점수, 비율, 내용 V와 가중합")
f.rows([
    ["가람역", "1", "0.707", "0.707", "0.248", "(1, 0)"],
    ["자전거", "2", "1.414", "1.414", "0.503", "(0, 1)"],
    ["두", "1", "0.707", "0.707", "0.248", "(2, 2)"],
    ["대", "1", "0.707", "가림", "0", "(1, 1)"],
], [112, 112, 112, 112, 112, 112], head=["토큰", "내적", "√2로 나눔", "뒤를 가림", "비율", "내용 V"],
    tones={1: "main", 3: "rest"}, right=(1, 2, 3, 4, 5), h=34)
f.box(24, f.y, 672, 40, "비율만큼 V를 섞은 결과 (0.745, 1.000)", tone="good")
f.y += 52
f.done("AI-02_다섯_번의_계산")

f = Fig("가리지 않으면 아직 오지 않은 '대'가 섞여요", "마스크가 있을 때와 없을 때의 비율 막대")
for name, parts, tone in (("마스크 있음", [("가람역 0.248", .248, "rest"), ("자전거 0.503", .503, "main"), ("두 0.248", .248, "rest")], "good"),
                          ("마스크 없음", [("가람역 0.199", .199, "rest"), ("자전거 0.403", .403, "main"), ("두 0.199", .199, "rest"), ("대 0.199", .199, "bad")], "bad")):
    f.text(24, f.y + 27, name, 14, tone, True)
    f.stack(parts, h=42, x=124, w=572)
f.y += 4
f.done("AI-02_마스크")

f = Fig("Q 헤드 16개가 K와 V 헤드 8개를 둘씩 나눠 써요", "Qwen3-1.7B의 Q 헤드 16개와 K, V 헤드 8개의 연결")
f.text(24, 78, "Q 헤드 16개", 14, "main", True)
f.text(24, 248, "K, V 헤드 8개", 14, "shared", True)
for i in range(16):
    f.box(24 + i * 42.3, 88, 36, 32, f"Q{i + 1}", tone="main", size=13)
for i in range(8):
    x = 24 + i * 84.6
    f.box(x + 6, 196, 66, 34, f"KV{i + 1}", tone="shared", size=14)
    f.line(x + 18, 120, x + 32, 196, "rest")
    f.line(x + 60, 120, x + 46, 196, "rest")
f.y = 262
f.done("AI-02_헤드")

f = Fig("한 층은 섞고, 더하고, 바꾸고, 더해요", "정규화, 어텐션, 더하기, 정규화와 FFN, 더하기와 옆으로 지나가는 원래 값의 길")
f.box(24, 96, 96, 56, "들어온\n벡터")
f.box(156, 96, 148, 56, "어텐션", sub="다른 토큰의 정보", tone="main")
f.box(340, 96, 70, 56, "더하기", tone="good", size=14)
f.box(446, 96, 140, 56, "FFN", sub="칸마다 바꾸기", tone="plan")
f.box(622, 96, 74, 56, "더하기", tone="good", size=14)
for a, b in ((120, 156), (304, 340), (410, 446), (586, 622)):
    f.arrow(a, 124, b, 124, tone="main")
for a, b in ((138, 375), (428, 659)):
    f.shapes.append(f'<path d="M{a} 124V188H{b}V154" stroke="{TONES["good"][0]}" stroke-width="2.5" fill="none" marker-end="url(#tip-good)"/>')
    f.text((a + b) / 2, 208, "원래 값도 그대로 보내요", 13, "good", True, anchor="middle")
f.y = 222
f.done("AI-02_한_층")

f = Fig("'대한민국의 수도는' 다음에 올 토큰의 확률이에요", "서울 0.404, 어디 0.148, 물음표 0.055, 언제 0.048 막대")
f.bars([("_서울", .404, "main", "0.404"), ("_어디", .148, "rest", "0.148"), ("?", .055, "rest", "0.055"), ("_언제", .048, "rest", "0.048")], .5, label_w=80)
f.done("AI-02_확률표")

f = Fig("모델 안에는 데이터베이스도 계산기도 없어요", "모델 안에 있는 것은 입력한 글과 학습된 숫자뿐이고, 재고와 정확한 계산과 지난 대화는 밖에서 넣어 줘야 하는 그림")
f.compare([
    ("안에 있는 것", "main", ["입력으로 받은 글", "학습된 숫자 약 17.2억 개", ("→ 다음 토큰의 확률표", "main")]),
    ("안에 없는 것", "bad", ["지금 재고가 든 데이터베이스", "75 - 60을 정확히 하는 계산기", ("→ 밖에서 구해 글로 넣어 줘요", "bad")]),
])
f.done("AI-02_안에_없는_것")
