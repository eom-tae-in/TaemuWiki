from ai_fig import Fig

f = Fig("검사를 모두 통과한 제안만 실행돼요", "네 가지 제안이 허용 목록, 형식, 승인 검사를 지나며 하나만 실행되는 그림")
for x, a, b in ((214, "허용 목록", "아는 이름인가"), (344, "형식", "스키마에 맞나"), (474, "승인", "쓰기만 확인")):
    f.text(x + 55, 72, a, 14, "plain", True, anchor="middle")
    f.text(x + 55, 90, b, 13, "rest", anchor="middle")
f.y = 102
for name, gates in (("find_station(500m)", "OOO"), ("목록에 없는 도구", "X"), ("region을 끼워 넣음", "OX"), ("승인 없는 예약", "OOX")):
    f.box(24, f.y, 166, 38, name, tone="main" if gates == "OOO" else "plain", size=14)
    prev = 190
    for i, g in enumerate(gates):
        x = 214 + i * 130
        f.arrow(prev, f.y + 19, x, f.y + 19, tone="good" if g == "O" else "bad")
        f.box(x, f.y, 106, 38, "통과" if g == "O" else "✕ 거절", tone="good" if g == "O" else "bad", size=14)
        prev = x + 106
    if gates == "OOO":
        f.arrow(prev, f.y + 19, 604, f.y + 19, tone="good")
        f.box(604, f.y, 92, 38, "실행", tone="good")
    f.y += 48
f.done("AI-07_한눈에_보기")

f = Fig("할 수 있는 일이 정해져 있어야 안전해요", "재고를 모두 넣기, SQL을 그대로 실행하기, 정해 둔 함수만 부탁받기의 비교")
f.compare([("재고를 모두 넣기", "bad", ["수천 곳이면 넘쳐요", "넣는 순간부터 낡아요"]), ("모델의 SQL 실행", "bad", ["다른 지역도 읽어요", "삭제도 할 수 있어요"]), ("정해 둔 함수만", "good", ["이름과 인자를 부탁", "서버가 실행"])])
f.done("AI-07_세_가지_방법")

f = Fig("거절과 실패도 같은 번호로 돌아와요", "제안 c1이 실행기를 지나 거절, 실패, 성공 가운데 하나가 되어 같은 번호로 대화에 붙는 그림")
f.box(24, 116, 120, 52, "제안", sub="번호 c1", tone="main")
f.arrow(144, 142, 186, 142, tone="main")
f.box(186, 116, 120, 52, "실행기", sub="검사와 실행", tone="plan")
for y, n, s, t in ((62, "거절", "tool_rejected", "bad"), (118, "실패", "tool_failed", "shared"), (174, "성공", "tool_succeeded", "good")):
    f.arrow(306, 142, 366, y + 24, tone=t)
    f.box(366, y, 150, 48, n, sub=s, tone=t)
    f.arrow(516, y + 24, 576, 142, tone=t)
f.box(576, 116, 120, 52, "대화", sub="c1의 결과", tone="main")
f.y = 236
f.done("AI-07_세_가지_결과")

f = Fig("설명에 적은 만큼 실수가 줄어요", "max_walk_m의 단위, origin의 허용 값, 없는 region 칸이 각각 막는 실수")
f.rows([["max_walk_m", "단위는 미터", "0.5를 넣음"], ["origin", "GARAM_EXIT_2만", "아무 주소나 넣음"], ["region", "칸이 없음", "다른 지역을 넣음"]],
       [180, 236, 256], head=["인자", "정의에 적은 것", "막는 실수"], tones={2: "plan"}, h=38, gap=8)
f.done("AI-07_도구_설명")

f = Fig("1분만 넘겨도 한 구간 값을 내요", "60분까지 0원, 61분부터 70분까지 200원, 71분부터 80분까지 400원인 막대와 75분 표시")
f.lanes([("초과요금", [(50, 60, "0원", "good"), (60, 70, "200원", "shared"), (70, 80, "400원", "bad")])], 50, 80, ticks=((50, "50분"), (60, "60분"), (70, "70분"), (75, "75분"), (80, "80분")), label_w=90, h=44)
f.done("AI-07_요금_계단")

f = Fig("코드의 순서가 곧 검사의 순서예요", "실행기의 네 가지 검사와 실행을 코드 한 줄씩과 결과로 짝지은 그림")
f.pairs([
    ("이름 찾기", "self._specs.get(call.name)", "없으면\nunknown_tool", "bad"),
    ("글을 JSON으로", "json.loads(call.arguments)", "깨졌으면\ninvalid_json", "bad"),
    ("형식 검사", "schema.problems(args, spec.parameters)", "틀리면\ninvalid_arguments", "bad"),
    ("쓰기 승인", "self._write_block(ctx, call, args)", "승인 없으면\n거절", "bad"),
    ("실행", "spec.handler(ctx, args, self._log)", "성공하면\ntool_succeeded", "good"),
], heads=("하는 일", "실행기의 코드", "결과"))
f.done("AI-07_실행기")

f = Fig("모델이 있든 없든 같은 실행기를 지나요", "코드가 정한 순서와 모델의 제안이 같은 실행기와 같은 답 조립을 지나는 그림")
f.box(24, 64, 190, 54, "기준선", sub="모델 0번, by: code", tone="rest")
f.box(24, 136, 190, 54, "에이전트", sub="모델 2번, by: model", tone="main")
f.box(290, 98, 160, 58, "실행기", sub="같은 검사와 기록", tone="plan")
f.box(526, 98, 170, 58, "답 조립", sub="S03, 400원", tone="good")
f.arrow(214, 91, 290, 118, tone="rest")
f.arrow(214, 163, 290, 136, tone="main")
f.arrow(450, 127, 526, 127, tone="good")
f.y = 202
f.done("AI-07_두_경로")

f = Fig("제안이 없어질 때까지 돌아요", "모델에게 묻고, 제안이 있으면 실행해 결과를 붙이고 다시 묻고, 없으면 답을 조립하는 반복")
f.box(24, 92, 150, 56, "모델에게 묻기", sub="대화와 도구 정의", tone="main")
f.box(262, 92, 170, 56, "실행기로 실행", tone="plan")
f.box(520, 92, 176, 56, "결과를 대화에 붙이기", tone="main", size=14)
f.arrow(174, 120, 262, 120, "제안 있음", tone="main")
f.arrow(432, 120, 520, 120, tone="main")
f.shapes.append('<path d="M608 92V68H99V90" stroke="#2F6FEB" stroke-width="2" fill="none" marker-end="url(#tip-main)"/>')
f.box(24, 204, 150, 44, "답 조립", tone="good")
f.arrow(99, 148, 99, 204, "제안 없음", tone="good")
f.box(262, 204, 170, 44, "멈춤", tone="bad")
f.arrow(347, 148, 347, 204, "한도 넘음", tone="bad")
f.y = 260
f.done("AI-07_반복문")

f = Fig("확인하기 전에는 '모른다'에서 시작해요", "재고와 요금 상태가 처음에는 unavailable이고 성공한 결과가 있을 때만 바뀌는 표")
f.rows([["재고", "unavailable", "found", "unavailable"], ["요금", "unavailable", "ok", "ok"]], [120, 184, 184, 184],
       head=["", "처음", "둘 다 성공", "재고만 실패"], h=40, gap=8, code=(1, 2, 3))
f.done("AI-07_모른다에서_시작")

f = Fig("도구는 다 골랐지만 인자는 두 번 틀렸어요", "도구 선택 32번 중 32번, 도구 인자 32번 중 30번, 최종 답 32번 중 30번 통과")
f.bars([("도구 선택", 32, "good", "32/32"), ("도구 인자", 30, "shared", "30/32"), ("최종 답", 30, "shared", "30/32")], 32, label_w=100, value_w=70)
f.done("AI-07_실제_모델")

f = Fig("모든 검사를 통과한 틀린 제안이에요", "세 대라는 질문을 모델이 min_bikes 2로 읽어 모든 검사를 통과하고 S03을 답하는 그림. 정답은 S04")
f.flow([("질문", "세 대", "plain"), ("제안", "min_bikes: 2", "bad"), ("검사", "모두 통과", "good"), ("답", "S03 (정답 S04)", "bad")], h=60)
f.done("AI-07_통과한_오답")
