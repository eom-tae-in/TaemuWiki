"""35-13 시스템 설계 종합 문제"""
from netfig import Net


def fig(name, title, desc): return Net("35-13", name, title, 0, desc)


f = fig("대표", "답안은 다섯 칸이에요", "되묻고, 숫자를 세고, 길을 그리고, 무너질 곳을 찾고, 버린 것을 말해요")
for i, (a, b, tone) in enumerate((("되묻기", "늦어도 되나요?", "main"), ("숫자", "1초에 몇 개?", "plan"), ("길", "누가 누구를?", "shared"), ("무너질 곳", "멈추면요?", "bad"), ("버린 것", "왜 안 골랐나요?", "good"))):
    x = 24 + i * 138; f.box(x, 78, 118, 52, a, tone=tone, size=16); f.text(x + 59, 154, b, 14, "rest", False, "middle")
    if i < 4: f.arrow(x + 119, 104, x + 136, 104, tone="rest")
f.done()

f = fig("짧은_주소", "문자 속 주소를 누르면", "문자 속 짧은 주소를 누르면 우리 서비스가 긴 주소를 알려 주고 손님은 가게로 가요")
f.box(24, 96, 176, 56, "손님", tone="main", size=17); f.box(272, 96, 176, 56, "우리 서비스", tone="shared", size=17); f.box(520, 96, 176, 56, "가게", tone="good", size=17)
f.arrow(202, 112, 270, 112, tone="main"); f.arrow(270, 138, 202, 138, tone="shared")
f.code(24, 186, "go.example.com/a1B2", "main"); f.code(272, 186, "Location: 긴 주소", "shared")
f.line(112, 95, 112, 74, "good"); f.line(112, 74, 608, 74, "good"); f.arrow(608, 74, 608, 94, tone="good")
f.text(24, 222, "하루 1억 번", 15, "plan", True); f.text(272, 222, "주소 10억 개", 15, "plan", True); f.text(520, 222, "남의 서버", 15, "rest", True)
f.done()

f = fig("문", "문은 공유기 뒤에 있어요", "앱이 누른 명령이 우리 서버를 거쳐 집 안의 문까지 가야 하는데 공유기는 바깥에서 먼저 온 연결을 막아요")
f.box(24, 110, 130, 56, "휴대전화", tone="main", size=16); f.box(218, 110, 130, 56, "우리 서버", tone="shared", size=16)
f.panel(420, 70, 276, 132, "집", "good"); f.box(438, 110, 104, 56, "공유기", tone="rest", size=16); f.box(576, 110, 104, 56, "문", tone="good", size=16)
f.arrow(156, 138, 216, 138, tone="main"); f.arrow(350, 138, 418, 138, tone="bad"); f.text(384, 126, "막힘", 14, "bad", True, "middle")
f.done()

f = fig("문서", "한 글자가 마흔아홉 명에게 가요", "한 문서를 쉰 명이 열고 있어서 한 사람이 고친 글자가 마흔아홉 명에게 가야 해요")
f.box(24, 112, 120, 52, "mina", tone="main", size=16); f.box(270, 112, 150, 52, "문서 하나", tone="shared", size=16)
for i, who in enumerate(("jun", "boss", "나머지 47명")): f.box(546, 66 + i * 52, 150, 42, who, tone="good", size=15); f.arrow(422, 138, 544, 87 + i * 52, tone="good")
f.arrow(146, 138, 268, 138, tone="main"); f.text(207, 126, "1초에 3번", 14, "main", True, "middle")
f.done()

f = fig("회의", "회의에 들어온 사람들의 회선", "집은 올리기 20 받기 100, 카페는 올리기 5 받기 20, 회사는 넉넉하지만 UDP가 막혀 있어요")
f.grid(72, [("집", [("20Mbps", "good"), ("100Mbps", "good"), ("열림", "good")]), ("카페", [("5Mbps", "bad"), ("20Mbps", "shared"), ("열림", "good")]), ("회사", [("200Mbps", "good"), ("200Mbps", "good"), ("막힘", "bad")])],
       heads=("올리기", "받기", "UDP"), x=100, w=596, h=42, size=16)
f.done()
