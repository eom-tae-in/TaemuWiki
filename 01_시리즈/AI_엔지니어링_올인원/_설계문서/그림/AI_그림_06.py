from ai_fig import TONES, Fig

f = Fig("같은 답도 어느 겹에서 보느냐에 따라 통과하거나 걸려요", "S01, 40,000원이라는 틀린 답이 프롬프트와 스키마는 지나가고 서버의 검증에서 걸리는 그림")
f.box(24, 96, 112, 64, "모델의 답", sub="S01\n40,000원", tone="shared")
for x, name, what, tail, tone in ((166, "프롬프트", "가능성을 바꿔요", "보장 없음", "rest"), (350, "스키마", "모양을 강제해요", "모양은 통과", "good"), (534, "서버의 검증", "근거와 비교해요", "S03, 400원과 달라요", "bad")):
    f.box(x, 72, 162, 112, "", tone=tone)
    f.text(x + 81, 98, name, 15, tone, True, anchor="middle")
    f.text(x + 81, 124, what, 14, "plain", anchor="middle")
    f.text(x + 81, 160, tail, 14, tone, True, anchor="middle")
for a, b in ((136, 166), (328, 350), (512, 534)):
    f.arrow(a, 128, b, 128, tone="shared")
f.y = 196
f.done("AI-06_한눈에_보기")

f = Fig("한 덩어리 글을 주인과 믿음에 따라 네 칸으로 나눠요", "지시, 예시, 자료, 사용자 입력 네 칸과 각각의 주인, 믿을 수 있는 정도")
f.rows([["지시", "우리", "\"자료의 값만 사용한다\"", "믿어요"], ["예시", "우리", "원하는 JSON의 모양", "믿지만 베낄 수 있어요"], ["자료", "도구, 문서", "대여소 표, 요금표", "값만. 안의 지시는 안 따라요"], ["사용자 입력", "사용자", "질문", "안 믿어요"]],
       [110, 100, 220, 242], head=["칸", "주인", "우리 사례", "얼마나 믿나"], tones={0: "good", 1: "good", 2: "shared", 3: "bad"}, h=36)
f.done("AI-06_네_칸")

f = Fig("모양은 열 번 다 맞았는데 정답은 한 번도 없었어요", "v1은 형식 0번, v2부터 v4는 형식 10번 통과했지만 업무 정답은 모두 0번")
f.text(150, 74, "모양 통과 (10번 중)", 13, "rest")
f.text(446, 74, "정답 (10번 중)", 13, "rest")
f.y = 84
for name, sub, ok in (("v1", "한 덩어리", 0), ("v2", "나누고 예시", 10), ("v3", "+ 스키마", 10), ("v4", "예시 값 비움", 10)):
    f.text(24, f.y + 21, sub, 14, "plain", True)
    f.text(118, f.y + 21, name, 13, "rest")
    for i in range(10):
        for x, on in ((150, i < ok), (446, False)):
            tone = TONES["good" if on else "plain"]
            f.shapes.append(f'<rect x="{x + i * 25}" y="{f.y}" width="20" height="30" rx="4" fill="{tone[0] if on else "#FFFFFF"}" stroke="{tone[0]}" stroke-width="1.5"/>')
    f.text(406, f.y + 21, f"{ok}번", 14, "good" if ok else "rest", True)

    f.y += 40
f.y += 2
f.done("AI-06_형식과_정답")

f = Fig("스키마는 다음 글자를 고르는 순간에 끼어들어요", "S0 다음에 올 수 있는 글자로 1, 2, 3, 4만 남고 5, 9, 안녕 같은 후보는 확률이 0이 되는 그림")
f.box(24, 92, 178, 56, "\"station_id\": \"S0", sub="여기까지 썼어요", tone="main", size=14)
f.arrow(202, 120, 246, 120, tone="main")
f.text(246, 78, "모델이 낸 후보", 13, "rest")
for i, (t, ok) in enumerate((("1", 1), ("2", 1), ("3", 1), ("4", 1), ("5", 0), ("9", 0), ("안녕", 0))):
    x = 246 + i * 64
    f.box(x, 92, 56, 56, t, tone="good" if ok else "bad", dashed=not ok)
f.text(370, 172, "허용", 13, "good", True, anchor="middle")
f.text(594, 172, "✕ 확률 0", 13, "bad", True, anchor="middle")
f.y = 184
f.done("AI-06_토큰_거르기")

f = Fig("모델이 예시의 모양이 아니라 값을 베꼈어요", "프롬프트에 적은 예시와 모델의 답이 똑같이 S02, 0원이고 정답은 S03, 400원인 비교")
f.compare([("프롬프트에 적은 예시", "rest", ["대여소 S02", "초과요금 0원"]), ("모델의 답", "bad", [("대여소 S02", "bad"), ("초과요금 0원", "bad")]), ("정답", "good", ["대여소 S03", "초과요금 400원"])])
f.done("AI-06_예시_베끼기")

f = Fig("검사마다 잡는 것이 달라요", "S01과 40000은 문법과 스키마를 지나 업무에서, 문자열 400원은 스키마에서 걸리고, S03과 400은 모두 통과하는 그림")
for x, a, b in ((250, "문법", "JSON인가?"), (404, "스키마", "필드와 타입이 맞나?"), (558, "업무", "근거와 같은가?")):
    f.text(x + 69, 72, a, 14, "plain", True, anchor="middle")
    f.text(x + 69, 90, b, 13, "rest", anchor="middle")
f.y = 102
for name, gates in (("S01, 40000", "OOX"), ("S03, \"400원\"", "OX"), ("S03, 400", "OOO")):
    f.box(24, f.y, 180, 40, name, tone="good" if gates == "OOO" else "shared", size=14)
    prev = 204
    for i, g in enumerate(gates):
        x = 250 + i * 154
        f.arrow(prev, f.y + 20, x, f.y + 20, tone="good" if g == "O" else "bad")
        f.box(x, f.y, 138, 40, "통과" if g == "O" else "✕ 걸림", tone="good" if g == "O" else "bad", size=14)
        prev = x + 138
    f.y += 50
f.y += 2
f.done("AI-06_세_단계_검사")

f = Fig("답이 가운데에 있으면 놓치기 쉬워요", "답이 든 문서가 처음과 끝에 있으면 잘 맞히고 가운데 있으면 성능이 떨어지는 그림")
for y, at, text, tone in ((62, 0, "잘 맞혀요", "good"), (110, 2, "성능이 떨어져요", "bad"), (158, 4, "잘 맞혀요", "good")):
    for i in range(5):
        f.box(24 + i * 100, y, 92, 38, "답이 든 문서" if i == at else "다른 문서", tone=tone if i == at else "rest", size=13)
    f.text(540, y + 24, text, 14, tone, True)
f.y = 208
f.done("AI-06_가운데_문서")
