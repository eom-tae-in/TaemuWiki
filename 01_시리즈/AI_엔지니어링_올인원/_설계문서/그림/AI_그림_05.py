from ai_fig import TONES, Fig

f = Fig("JSON 하나를 보내고 글과 이유와 토큰 수를 받아요", "Agent가 모델 이름, 메시지, 도구 설명, 출력 한도를 보내고 모델 서버가 글이나 제안, 멈춘 이유, 토큰 수를 돌려주는 그림")
f.box(24, 64, 220, 176, "", tone="main")
f.text(40, 88, "보내는 것 (HTTP POST)", 14, "main", True)
for i, t in enumerate(("모델 이름", "대화 전체 (매번 다시)", "도구 설명", "출력 한도")):
    f.box(38, 98 + i * 34, 192, 28, t, size=14, tone="shared" if i == 1 else "plain")
f.box(300, 116, 120, 72, "모델 서버", sub="앞 요청을\n기억 안 해요", tone="plan")
f.box(476, 64, 220, 176, "", tone="good")
f.text(492, 88, "받는 것", 14, "good", True)
for i, t in enumerate(("글 조각 또는 도구 제안", "멈춘 이유", "사용한 토큰 수")):
    f.box(490, 98 + i * 34, 192, 28, t, size=14)
f.arrow(244, 152, 300, 152, tone="main")
f.arrow(420, 152, 476, 152, tone="good")
f.y = 252
f.done("AI-05_한눈에_보기")

f = Fig("모양은 같아도 실력은 서버마다 달라요", "SDK가 규격에 맞는 JSON을 만들어 보내고 OpenAI, vLLM, 모의 서버가 받아 처리하는 그림")
f.box(24, 96, 170, 70, "SDK", sub="JSON을 만들어\n보내 줘요")
f.box(262, 96, 160, 70, "규격", sub="요청과 응답\nJSON의 모양", tone="plan")
f.arrow(194, 131, 262, 131, tone="main")
for i, (n, s) in enumerate((("OpenAI의 서비스", ""), ("vLLM", ""), ("이 책의 모의 서버", ""))):
    f.box(506, 64 + i * 46, 190, 38, n, tone="shared", size=14)
    f.arrow(422, 131, 506, 83 + i * 46, tone="shared")
f.y = 212
f.done("AI-05_규격_서버_SDK")

f = Fig("응답에서는 이 네 곳만 먼저 봐요", "content는 null, tool_calls의 arguments는 문자열, finish_reason은 tool_calls, 토큰은 411과 66")
f.rows([["finish_reason", "\"tool_calls\"", "답이 아니라 부탁"], ["content", "null", "글은 비어 있어요"], ["arguments", "\"{\\\"origin\\\": …}\"", "객체가 아니라 문자열"], ["usage", "411 + 66 = 477", "입력 + 출력 토큰"]],
       [130, 190, 352], tones={2: "shared"}, h=36, code=(1,))
f.done("AI-05_응답_읽기")

f = Fig("바깥 모양은 문 앞에서 한 번만 바꿔요", "vLLM과 모의 서버의 응답을 어댑터가 ModelReply로 바꿔 에이전트에 넘기는 그림")
f.box(24, 64, 150, 44, "vLLM의 응답", tone="shared", size=14)
f.box(24, 120, 150, 44, "모의 서버의 응답", tone="shared", size=14)
f.box(250, 84, 150, 60, "어댑터", sub="openai_compat.py", tone="plan")
f.box(476, 84, 220, 60, "에이전트", sub="ModelReply만 알아요", tone="main")
f.arrow(174, 86, 250, 104, tone="shared")
f.arrow(174, 142, 250, 124, tone="shared")
f.arrow(400, 114, 476, 114, tone="main")
f.y = 176
f.done("AI-05_어댑터")

f = Fig("재시도가 겹치면 한 요청이 아홉 번이 돼요", "우리 코드의 세 번 시도마다 SDK가 세 번씩 시도해 최대 아홉 번 호출하는 그림")
f.text(176, 74, "SDK의 시도: 처음 1 + 재시도 2", 13, "rest")
f.y = 84
for i in range(3):
    f.box(24, f.y, 130, 38, f"우리 시도 {i + 1}", tone="plan", size=14)
    f.arrow(154, f.y + 19, 176, f.y + 19, tone="plan")
    for k in range(3):
        f.box(176 + k * 176, f.y, 168, 38, f"모델 호출 {i * 3 + k + 1}", tone="bad", size=14)
    f.y += 46
f.y += 4
f.done("AI-05_겹친_재시도")

f = Fig("두 번째 요청에는 앞의 것이 모두 다시 들어가요", "첫 요청의 system, user, tools 뒤에 assistant의 제안과 tool 결과 둘이 더해지는 그림")
for y, name, extra in ((64, "1번째 요청", False), (118, "2번째 요청", True)):
    f.text(24, y + 27, name, 14, "plain", True)
    for i, (t, w) in enumerate((("tools", 74), ("system", 82), ("user", 74))):
        x = 116 + (0, 80, 168)[i]
        f.box(x, y, w, 42, t, tone="rest", size=14)
    if extra:
        for x, w, t, s, tone in ((364, 126, "assistant", "c1, c2 제안", "main"), (496, 98, "tool", "c1 결과", "good"), (600, 96, "tool", "c2 결과", "good")):
            f.box(x, y, w, 42, t, sub=s, tone=tone, size=13)
f.text(116, 180, "다시 보내는 것", 13, "rest")
f.text(364, 180, "새로 더한 것", 13, "main", True)
f.y = 192
f.done("AI-05_두_번째_요청")

f = Fig("도구를 부를 때마다 입력이 길어져요", "입력이 500토큰씩 늘어 1,000, 1,500, 2,000토큰으로 쌓이는 막대")
f.bars([("1번째 호출", 1000, "main", "1,000토큰"), ("2번째 호출", 1500, "main", "1,500토큰"), ("3번째 호출", 2000, "main", "2,000토큰")], 2300, label_w=100)
f.done("AI-05_쌓이는_입력")

f = Fig("조각을 이어 붙이고, 이유가 올 때까지 기다려요", "빈 조각, 모의, 답, 변이, 멈춘 이유, DONE이 차례로 오는 스트림")
for i, (t, s, tone) in enumerate((("(역할만)", "", "rest"), ("모의", "delta", "main"), ("_답", "delta", "main"), ("변이", "delta", "main"), ("length", "멈춘 이유", "shared"), ("[DONE]", "끝 표시", "rest"))):
    x = 24 + i * 114
    f.box(x, 64, 102, 52, t, sub=s, tone=tone, size=14)
    if i < 5:
        f.arrow(x + 102, 90, x + 114, 90, tone="rest")
f.text(24, 146, "화면에 쌓이는 글", 14, "plain", True)
for i, t in enumerate(("모의", "모의 답", "모의 답변이")):
    f.text(138 + i * 114, 146, t, 14, "main", True)
f.y = 158
f.done("AI-05_스트림_조각")

f = Fig("끊긴 스트림도 상태 코드는 200이에요", "정상 스트림과 중간에 끊긴 스트림 모두 200으로 시작하지만 끊긴 쪽에는 멈춘 이유가 없는 비교")
for y, name, tone, tail in ((64, "정상", "good", "stop"), (120, "끊김", "bad", None)):
    f.text(24, y + 26, name, 14, tone, True)
    f.box(90, y, 100, 40, "200", tone="rest", size=14)
    for i in range(3 if tail else 2):
        f.box(202 + i * 112, y, 100, 40, f"조각 {i + 1}", tone="main", size=14)
    if tail:
        f.box(538, y, 158, 40, "finish_reason", tone="good", size=14)
    else:
        f.text(436, y + 26, "✕ 연결이 닫혔어요", 14, "bad", True)
f.y = 172
f.done("AI-05_끊긴_스트림")

f = Fig("한 칸이라도 연결을 안 닫으면 GPU는 계속 돌아요", "화면, 우리 서버, 모델 서버로 취소가 이어질 때와 우리 서버에서 멈출 때의 비교")
for y, name, tone, mid, end in ((64, "이어질 때", "good", "뒤쪽 연결도 닫음", "만들기를 멈춤"), (134, "멈출 때", "bad", "뒤쪽 연결을 안 닫음", "토큰을 계속 만듦")):
    f.text(24, y + 32, name, 14, tone, True)
    f.box(110, y, 130, 52, "화면", sub="그만을 눌러요", size=14)
    f.box(312, y, 170, 52, "우리 서버", sub=mid, tone=tone, size=14)
    f.box(554, y, 142, 52, "모델 서버", sub=end, tone=tone, size=14)
    f.arrow(240, y + 26, 312, y + 26, "끊김", tone="good")
    if tone == "good":
        f.arrow(482, y + 26, 554, y + 26, "끊김", tone="good")
    else:
        f.line(482, y + 26, 554, y + 26, "bad", dashed=True)
        f.text(518, y + 20, "✕", 16, "bad", True, anchor="middle")
f.y = 200
f.done("AI-05_취소_전파")

f = Fig("말이 오가는 방향이 달라요", "한 번에 응답은 요청과 응답 하나씩, SSE는 요청 하나에 응답 여럿, WebSocket은 양쪽이 아무 때나")
for (x, w), (name, tone, arrows) in zip(f.cols(3), (("한 번에 응답", "rest", ">...<"), ("SSE", "good", "><<<<"), ("WebSocket", "shared", "><><>"))):
    f.shapes.append(f'<rect x="{x:g}" y="60" width="{w:g}" height="158" rx="10" fill="#FFFFFF" stroke="{TONES[tone][0]}" stroke-width="1.5"/>')
    f.text(x + w / 2, 82, name, 15, tone, True, anchor="middle")
    f.text(x + 12, 102, "브라우저", 13, "rest")
    f.text(x + w - 12, 102, "서버", 13, "rest", anchor="end")
    for i, a in enumerate(arrows):
        y = 116 + i * 22
        if a == ">":
            f.arrow(x + 16, y, x + w - 16, y, tone="main")
        elif a == "<":
            f.arrow(x + w - 16, y, x + 16, y, tone=tone if tone != "rest" else "good")
f.y = 230
f.done("AI-05_세_가지_방향")

f = Fig("이미 보여 준 글은 되돌릴 수 없어요", "초안을 글자마다 보내면 틀린 답이 화면에 먼저 찍히고, 진행 단계만 보내면 검증한 답만 보이는 시간표")
f.cap("초안을 글자마다 내보내면", "bad", bold=True)
f.lanes([("화면", [(0, 6, "S01이에요…", "bad"), (7.4, 10, "취소할 수 없어요", "bad")]), ("서버", [(0, 6, "초안 만들기", "main"), (6, 7.4, "검증", "plan")])], 0, 10, label_w=60, h=30, gap=6)
f.y += 6
f.cap("진행 단계만 내보내면", "good", bold=True)
f.lanes([("화면", [(0, 3, "대여소를 찾는 중", "rest"), (3, 7.4, "요금을 계산하는 중", "rest"), (7.4, 10, "검증한 답", "good")]), ("서버", [(0, 6, "초안 만들기", "main"), (6, 7.4, "검증", "plan")])], 0, 10, label_w=60, h=30, gap=6)
f.done("AI-05_스트리밍과_검증")
