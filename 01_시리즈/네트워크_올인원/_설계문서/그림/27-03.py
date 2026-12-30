"""27-03 라우팅 테이블과 Internet Gateway. 막힌 자리와 주소는 _examples/27-01에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("27-03", "대표", "들어온 요청의 답이 못 나갔어요", 0, "손님의 요청은 인터넷 게이트웨이를 지나 서버까지 왔지만, 서버의 서브넷에 밖으로 가는 길이 없어 답이 멈췄어요")
xs = (24, 262, 500)
for x, name, sub, tone in zip(xs, ("손님", "인터넷 게이트웨이", "서버"), ("203.0.113.10", "공인 주소를 바꿔 줌", "10.0.0.60"), ("main", "shared", "good")): f.box(x, 74, 196, 56, name, sub=sub, tone=tone, size=15)
f.arrow(122, 160, 356, 160, tone="main"); f.arrow(364, 160, 594, 160, tone="main"); f.text(24, 165, "요청", 14, "main", True)
f.line(500, 200, 594, 200, "bad", dashed=True); f.text(24, 205, "답", 14, "bad", True); f.text(490, 205, "라우팅 테이블에 갈 길이 없음", 14, "bad", True, "end")
f.done()

f = Net("27-03", "포개진_길", "10.0.20.40으로 가는 길 셋", 0, "세 줄이 모두 맞지만 가장 좁은 10.0.20.0/24가 이겨요")
f.panel(24, 62, 672, 176, "0.0.0.0/0  →  NAT Gateway", "rest"); f.panel(60, 96, 600, 128, "10.0.0.0/16  →  local", "main"); f.panel(96, 130, 528, 80, "10.0.20.0/24  →  방화벽", "good")
f.box(270, 160, 180, 38, "10.0.20.40", tone="good", size=15)
f.done()

f = Net("27-03", "짝짓기", "같은 요청을 양쪽에서 봤어요", 0, "게이트웨이가 받는 곳만 공인 주소에서 사설 주소로 바꿔요. 손님의 주소는 그대로예요")
for x, title, to in ((24, "손님 쪽", "198.51.100.20"), (410, "서버 쪽", "10.0.0.50")):
    f.text(x, 80, title, 14, "main", True)
    f.box(x, 92, 286, 38, "보낸 곳  203.0.113.10", tone="plain", size=14); f.box(x, 138, 286, 38, "받는 곳  " + to, tone="shared", size=14)
f.arrow(316, 157, 404, 157, tone="shared")
f.done()

f = Net("27-03", "거치기", "앱과 DB 사이에 방화벽 끼우기", 0, "가는 길과 오는 길 모두 방화벽을 가리켜야 방화벽이 연결 전체를 봐요")
for x, name, tone in ((24, "앱", "main"), (290, "방화벽", "shared"), (556, "DB", "good")): f.box(x, 96, 140, 70, name, tone=tone, size=16)
f.arrow(168, 116, 286, 116, tone="main"); f.arrow(434, 116, 552, 116, tone="main"); f.arrow(552, 146, 434, 146, tone="good"); f.arrow(286, 146, 168, 146, tone="good")
f.text(227, 88, "앱의 테이블", 13, "main", True, "middle"); f.text(493, 188, "데이터의 테이블", 13, "good", True, "middle")
f.done()
