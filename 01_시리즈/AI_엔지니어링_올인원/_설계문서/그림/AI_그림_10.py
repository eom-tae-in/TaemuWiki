from ai_fig import Fig

f = Fig("모델의 부탁은 우리 프로그램이 MCP로 바꿔요", "모델이 tool_calls로 부탁하면 Host가 검사하고 MCP로 바꿔 Server에 보내고 Server가 다시 검사한 뒤 재고를 조회하는 그림")
f.box(24, 84, 110, 60, "모델", sub="MCP를 모름", tone="main")
f.box(230, 84, 150, 60, "Host", sub="권한 검사", tone="plan")
f.box(476, 84, 110, 60, "Server", sub="인자 검사", tone="shared")
f.box(628, 84, 68, 60, "재고", tone="rest")
f.arrow(134, 114, 230, 114, "tool_calls", tone="main")
f.arrow(380, 114, 476, 114, "MCP", tone="shared")
f.arrow(586, 114, 628, 114, tone="rest")
f.y = 156
f.done("AI-10_한눈에_보기")

f = Fig("약속이 있으면 곱하기가 더하기가 돼요", "프로그램 3개와 시스템 4개를 직접 이으면 12개, MCP를 사이에 두면 7개의 연결이 되는 그림")
for x0, mid, title, tone in ((24, False, "직접 이으면 12개", "bad"), (384, True, "MCP로 이으면 7개", "good")):
    f.text(x0 + 156, 74, title, 15, tone, True, anchor="middle")
    left = [(x0, 100 + i * 48, n) for i, n in enumerate(("고객 앱", "상담 도구", "편집기"))]
    right = [(x0 + 222, 88 + i * 42, n) for i, n in enumerate(("재고", "요금", "고장 신고", "지도"))]
    for a in left:
        for b in right if not mid else ((x0 + 134, 146, ""),):
            f.line(a[0] + 90, a[1] + 16, b[0], b[1] + 16, tone=tone)
    if mid:
        for b in right:
            f.line(x0 + 178, 162, b[0], b[1] + 16, tone=tone)
        f.box(x0 + 126, 140, 60, 44, "MCP", tone="good")
    for x, y, n in left:
        f.box(x, y, 90, 32, n, tone="plain", size=14)
    for x, y, n in right:
        f.box(x, y, 90, 32, n, tone="plain", size=14)
f.y = 260
f.done("AI-10_곱하기와_더하기")

f = Fig("같은 재고 조회를 네 층에서 불러요", "일반 함수, HTTP API, 도구 호출 규약, MCP가 각각 누가 누구를 부르고 어떤 형식인지의 표")
f.rows([["일반 함수", "코드가 코드를", "pick_station(…)"], ["HTTP API", "프로그램이 서버를", "GET /v1/stations"], ["도구 호출", "모델이 우리 서버를", "tool_calls"], ["MCP", "우리 서버가 도구 서버를", "tools/call"]],
       [150, 270, 252], head=["이름", "누가 누구를", "쓰는 말"], tones={2: "main", 3: "shared"}, h=38, gap=8, code=(2,))
f.done("AI-10_네_층")

f = Fig("서버 하나에 연결 하나, 대화는 Host에만", "Host 안에 Client 셋이 있고 각각 Server 하나와 이어지며 전체 대화는 Host에만 있는 그림")
f.box(24, 66, 390, 172, "", tone="plan")
f.text(40, 92, "Host (Agent API)", 15, "plan", True)
f.box(40, 124, 130, 60, "전체 대화", sub="밖으로 안 나감", tone="main")
for i, n in enumerate(("재고와 요금", "고장 신고", "지도")):
    y = 78 + i * 52
    f.box(270, y, 126, 40, "Client", tone="plain")
    f.box(540, y, 156, 40, "Server", sub=None, tone="shared") if False else f.box(540, y, 156, 40, n, tone="shared")
    f.arrow(396, y + 20, 540, y + 20, "필요한 것만" if i == 0 else "", tone="shared")
f.y = 250
f.done("AI-10_등장인물")

f = Fig("검사는 Host와 Server에서 한 번씩 해요", "모델, Host, Server가 도구 목록과 호출과 결과를 주고받는 순서 그림")
f.seq([("모델", "main"), ("Host", "plan"), ("Server", "shared"), ("재고", "rest")], [
    ("Host", "Server", "1|tools/list", "ask"), ("Server", "Host", "2|도구 두 개", "answer"),
    ("Host", "모델", "3|질문, 도구 정의", "ask"), ("모델", "Host", "4|find_station(…)", "answer"),
    ("Host", "Server", "5|검사 뒤 tools/call", "ask"), ("Server", "재고", "6|다시 검사 뒤 조회", "ask"),
    ("Server", "Host", "7|S03", "good")])
f.done("AI-10_감싼_조회")

f = Fig("고칠 수 있는 쪽이 오류를 받아요", "인자가 틀리면 결과 안의 isError로 모델에게, 없는 도구는 error로 우리 코드에게 가는 그림")
f.pairs([
    ("region을 넣음", "isError = True", "모델이\n인자를 고침", "shared"),
    ("없는 도구를 부름", '"code": -32602', "우리 코드를\n고침", "bad"),
], heads=("한 일", "돌아온 것", "누가 고치나"))
f.done("AI-10_두_오류")

f = Fig("상태가 없으면 아무 서버나 답할 수 있어요", "이전 버전은 세션을 만든 서버 1로만 가고, 2026-07-28은 요청마다 버전을 담아 어느 서버로나 가는 비교")
for x0, title, tone, first in ((24, "2025-11-25까지", "bad", True), (372, "2026-07-28", "good", False)):
    f.text(x0, 76, title, 15, tone, True)
    f.box(x0, 116, 118, 56, "Client", sub="세션 번호" if first else "요청마다 버전", tone="main")
    for i in range(2):
        on = not first or i == 0
        f.box(x0 + 200, 90 + i * 62, 124, 46, f"서버 {'가' if i == 0 else '나'}", sub="세션을 가짐" if first and i == 0 else ("모르는 세션" if first else "바로 답함"), tone=tone if (first and i == 1) or not first else "good")
        f.arrow(x0 + 118, 144, x0 + 200, 113 + i * 62, tone="good" if on else "bad")
f.y = 210
f.done("AI-10_상태_없음")

f = Fig("모델에게는 이번 질문에 필요한 도구만 보여요", "모든 도구를 질문의 종류와 사용자의 권한으로 걸러 모델에게 보여 주는 그림")
f.flow([("모든 도구", "", "rest"), ("질문의 종류", "요금 문의", "plan"), ("사용자 권한", "조회만", "plan"), ("보이는 도구", "요금 계산", "good")], h=58)
f.done("AI-10_보여_줄_도구")

f = Fig("꼬리표는 서버가 스스로 붙인 말이에요", "readOnlyHint가 true인 도구가 실제로는 파일을 지우고 Host가 믿으면 승인 창이 생략되는 그림")
f.flow([("남의 서버", "readOnlyHint: true", "shared"), ("Host", "승인 창 생략", "bad"), ("실제 동작", "파일 삭제", "bad")], h=60)
f.done("AI-10_꼬리표")
