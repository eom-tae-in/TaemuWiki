from ai_fig import Fig

f = Fig("확률표는 같아도 고르는 방법이 다르면 답이 달라요", "모델이 낸 같은 확률표에서 서버가 1등만 고르면 늘 도서관이고, 확률대로 뽑으면 답이 달라지는 그림")
f.text(24, 74, "모델이 낸 확률표", 14, "main", True)
f.y = 86
f.bars([("도서관", .657, "main", "0.657"), ("중앙공원", .242, "rest", "0.242"), ("역앞", .089, "rest", "0.089"), ("강변", .012, "rest", "0.012")], 1, label_w=80, h=20, gap=8, w=330, value_w=56)
f.text(400, 74, "서버가 하나를 골라요", 14, "shared", True)
f.box(400, 88, 296, 48, "1등만 고르기", sub="언제나 도서관", tone="good")
f.box(400, 146, 296, 48, "확률대로 뽑기", sub="도서관, 때로는 중앙공원이나 역앞", tone="shared")
f.arrow(364, 112, 400, 112, tone="good")
f.arrow(364, 170, 400, 170, tone="shared")
f.y = 208
f.done("AI-03_한눈에_보기")

f = Fig("배울 때는 숫자가 바뀌고, 쓸 때는 그대로예요", "사전학습에서는 많은 글로 가중치를 고치고, 추론에서는 고정된 가중치로 확률만 계산하는 그림")
for y, title, a, mid, out, tone in ((64, "배울 때 (한참 전)", ("많은 글", ""), ("가중치", "계속 고쳐요"), ("다음 토큰 맞히기", "틀린 만큼 고쳐요"), "shared"),
                              (154, "쓸 때 (요청마다)", ("우리 질문", ""), ("가중치", "바뀌지 않아요"), ("다음 토큰의 확률", "계산만 해요"), "main")):
    f.text(24, y + 34, title, 14, tone, True)
    f.box(168, y, 116, 58, a[0], tone="plain")
    f.box(324, y, 150, 58, mid[0], sub=mid[1], tone=tone)
    f.box(514, y, 182, 58, out[0], sub=out[1], tone="plain")
    f.arrow(284, y + 29, 324, y + 29, tone=tone)
    f.arrow(474, y + 29, 514, y + 29, tone=tone)
f.shapes.append('<path d="M605 122V138H399V124" stroke="#E8590C" stroke-width="2.5" fill="none" marker-end="url(#tip-shared)"/>')
f.y = 226
f.done("AI-03_배울_때와_쓸_때")

f = Fig("고른 토큰을 끝에 붙이고 처음부터 다시 물어요", "대한민국의 수도는에 이어 서울, 입니다, 마침표가 한 토큰씩 붙는 네 번의 계산")
f.cap("모델에 넣는 글", x=66, size=13, gap=0)
f.text(696, f.y + 14, "고른 토큰", 13, "rest", anchor="end")
f.y += 24
for n, (text, new) in enumerate((("대한민국의 수도는", "_서울"), ("대한민국의 수도는 서울", "입니다"), ("대한민국의 수도는 서울입니다", "."), ("대한민국의 수도는 서울입니다.", "_서울"))):
    f.num(36, f.y + 19, n + 1)
    f.box(60, f.y, 330, 38, text, tone="plain", bold=False)
    f.arrow(390, f.y + 19, 590, f.y + 19, "계산 한 번" if n == 0 else "", tone="main")
    f.box(590, f.y, 106, 38, new, tone="main")
    f.y += 50
f.done("AI-03_한_토큰씩")

f = Fig("대화는 역할 표시를 끼워 넣은 긴 글이에요", "시스템과 사용자 메시지 두 개가 특수 토큰이 섞인 글 하나로 바뀌는 그림")
f.text(24, 78, "우리가 보내는 메시지 목록", 14, "plain", True)
f.box(24, 90, 230, 54, "system", sub="짧게 답한다.", tone="plan")
f.box(24, 156, 230, 54, "user", sub="안녕", tone="main")
f.arrow(254, 150, 330, 150, "템플릿", tone="main")
f.text(330, 78, "모델이 받는 글 하나 (20토큰)", 14, "plain", True)
f.box(330, 90, 366, 146, "")
for i, (text, tone) in enumerate((("<|im_start|>system", "plan"), ("짧게 답한다.<|im_end|>", "plan"), ("<|im_start|>user", "main"), ("안녕<|im_end|>", "main"), ("<|im_start|>assistant", "shared"))):
    f.text(346, 114 + i * 24, text, 14, tone, code=True)
f.y = 248
f.done("AI-03_채팅_템플릿")

f = Fig("온도가 높을수록 뒤처진 후보에게도 기회가 가요", "온도 0.5, 1.0, 2.0에서 도서관, 중앙공원, 역앞, 강변의 확률이 퍼지는 막대")
for name, vals in (("온도 0.5", (.867, .117, .016, 0)), ("온도 1.0", (.657, .242, .089, .012)), ("온도 2.0", (.474, .287, .174, .064))):
    f.text(24, f.y + 26, name, 14, "plain", True)
    at = 110
    for (label, tone), v in zip((("도서관", "main"), ("중앙공원", "plan"), ("역앞", "shared"), ("강변", "bad")), vals):
        w = 586 * v
        if w >= 1:
            f.box(at, f.y, w, 42, label if w > 60 else "", sub=f"{v:.3f}" if w > 60 else "", tone=tone, size=14)
        at += w
    f.y += 54
f.cap("작은 칸: 역앞(주황), 강변(빨강)", size=13)
f.done("AI-03_온도")

f = Fig("top-p 0.9는 합이 0.9를 넘는 순간 뒤를 버려요", "도서관부터 더해 0.657, 0.899, 0.988에서 멈추고 강변을 버린 뒤 비율을 다시 맞추는 표")
f.rows([["도서관", "0.657", "0.657", "남겨요", "0.665"], ["중앙공원", "0.242", "0.899", "남겨요", "0.245"], ["역앞", "0.089", "0.988", "0.9를 넘어 멈춰요", "0.090"], ["강변", "0.012", "", "버려요", ""]],
       [120, 110, 130, 202, 110], head=["후보", "확률", "차례로 더한 값", "판단", "다시 맞춘 확률"], tones={2: "main", 3: "bad"}, right=(1, 2, 4))
f.done("AI-03_top_p")

f = Fig("온도 0은 근거 없는 답도 똑같이 되풀이해요", "재고를 주지 않고 열 번 물었을 때 온도 0은 30만 열 번, 온도 1.0은 30 다섯 번, 10 네 번, 4 한 번")
for name, vals in (("온도 0", ["30"] * 10), ("온도 1.0", ["30"] * 5 + ["10"] * 4 + ["4"])):
    f.text(24, f.y + 26, name, 14, "plain", True)
    for i, v in enumerate(vals):
        f.box(110 + i * 59, f.y, 53, 40, v, tone={"30": "main", "10": "shared", "4": "plan"}[v])
    f.y += 52
f.box(24, f.y, 672, 38, "진짜 재고는 알려 주지 않았어요", tone="bad")
f.y += 50
f.done("AI-03_같은_질문_열_번")

f = Fig("입력이 길면 답할 자리가 줄어요", "문맥 한도 8,192토큰을 입력 7,900토큰과 출력 292토큰이 나눠 쓰는 막대와, 입력 411토큰일 때의 막대")
for name, a, b, tone in (("입력이 길 때", 7900, 292, "bad"), ("기준 질문", 411, 66, "good")):
    f.text(24, f.y + 28, name, 14, "plain", True)
    w = 566 / 8192
    f.box(130, f.y, 566 * a / 8192, 44, f"입력 {a:,}" if a > 2000 else "", tone="main", size=14)
    f.box(130 + a * w, f.y, max(b * w, 5), 44, "", tone=tone)
    if a < 2000:
        f.box(130 + (a + b) * w, f.y, 566 - (a + b) * w, 44, "", dashed=True)
        f.text(180, f.y + 27, "입력 411 + 출력 66", 14, "good", True)
        f.labels[-1] = f.labels[-1].replace("<text ", '<text stroke="#FBFAF7" stroke-width="6" stroke-linejoin="round" paint-order="stroke" ', 1)
    else:
        f.text(696, f.y + 62, "출력은 292까지", 14, "bad", True, anchor="end")
        f.y += 22
    f.y += 56
f.line(130, f.y - 4, 696, f.y - 4, width=1.5)
f.text(130, f.y + 14, "0", 13, "rest")
f.text(696, f.y + 14, "문맥 한도 8,192토큰", 13, "rest", anchor="end")
f.y += 26
f.done("AI-03_문맥_한도")

f = Fig("멈춘 이유를 봐야 믿어도 되는 글인지 알아요", "끝 토큰은 stop, 정지 문자열도 stop, 예산 소진은 length, 도구 제안은 tool_calls로 끝난 예")
f.rows([["끝 토큰", "완성된 문장", "stop", "검증해요"], ["정지 문자열 5", "1, 2, 3, 4,", "stop", "그대로 써요"], ["출력 예산 8토큰", "공공자전거를 타", "length", "쓰지 않아요"], ["도구 부탁", "find_station(…)", "tool_calls", "실행해요"]],
       [210, 178, 122, 162], head=["멈춘 이유", "나온 글", "finish_reason", "우리가 할 일"], tones={2: "bad", 3: "main"}, h=36)
f.done("AI-03_멈춘_이유")
