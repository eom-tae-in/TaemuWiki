"""01-02 인터넷의 역사와 웹. 실습 결과는 _examples/01-02에서 2026-12-23에 본 것이에요."""
from netfig import Net

f = Net("01-02", "대표", "웹은 길 위의 여러 서비스 중 하나", 0, "위에는 웹, 이메일, 원격 접속, Redis가 있고 가운데 IP 하나가 있고 아래에는 Ethernet, Wi-Fi, 이동통신이 있어요")
for i, (a, tone) in enumerate((("웹", "main"), ("이메일", "rest"), ("원격 접속", "rest"), ("Redis", "rest"))): f.box(24 + i * 172, 72, 156, 46, a, tone=tone, size=16)
f.box(24, 130, 672, 42, "TCP와 UDP", tone="plan", size=16); f.box(204, 184, 312, 48, "IP 하나", tone="shared", size=18)
for i, a in enumerate(("Ethernet", "Wi-Fi", "이동통신")): f.box(24 + i * 229, 244, 214, 46, a, tone="good", size=16)
f.done()

f = Net("01-02", "연표", "웹보다 인터넷이 먼저예요", 0, "1969년 ARPANET, 1983년 TCP/IP 전환, 1989년 웹 제안, 1993년 웹 공개 순서예요")
f.line(40, 130, 680, 130, "rest")
for y, a, tone in ((1969, "첫 연결", "rest"), (1983, "TCP/IP로 전환", "shared"), (1989, "웹 제안", "main"), (1993, "웹 공개", "main")):
    x = 60 + (y - 1969) * 23.5; f.line(x, 118, x, 142, tone); up = y in (1989,); f.text(x, 104 if not up else 104, str(y), 16, tone, True, "middle"); f.text(x, 166 if y != 1989 else 190, a, 15, tone, True, "middle")
f.done()

f = Net("01-02", "다른_길", "가운데가 고장 나도 대화는 남아요", 0, "가운데 라우터 하나가 멈춰도 대화의 기억은 양 끝에 있어서 다른 라우터로 이어 가요")
f.box(24, 122, 150, 60, "노트북", "대화를 기억", tone="main", size=16); f.box(546, 122, 150, 60, "서버", "대화를 기억", tone="main", size=16)
f.box(290, 72, 140, 52, "라우터", "고장", tone="bad", size=16); f.box(290, 180, 140, 52, "다른 라우터", tone="good", size=16)
f.line(176, 142, 288, 100, "bad"); f.arrow(176, 164, 288, 204, tone="good"); f.arrow(432, 204, 544, 164, tone="good")
f.done()

f = Net("01-02", "범위", "누가 들어올 수 있나요", 0, "인터넷은 누구나, 엑스트라넷은 허락한 회사까지, 인트라넷은 우리 회사만 들어와요")
f.panel(24, 66, 672, 176, "인터넷: 누구나", "good"); f.panel(150, 100, 520, 126, "엑스트라넷: 허락한 회사까지", "shared"); f.box(290, 142, 356, 66, "인트라넷: 우리 회사만", tone="main", size=17)
f.done()

f = Net("01-02", "세_번", "연결은 셋 다 됐어요", 0, "시각 서버와 웹 서버에는 맞는 방식으로 물어 답을 받았고, 시각 서버에 HTTP로 물으면 형식이 달라 거절해요")
f.match(76, [("시각 서버에 그냥", "nc -w 2 127.0.0.1 7000", "07:22:03", "good"), ("웹 서버에 HTTP로", "curl -s http://127.0.0.1:8080/time", "07:22:03", "good"), ("시각 서버에 HTTP로", "curl http://127.0.0.1:7000/", "약속이 달라요", "bad")], widths=(170, 300, 150))
f.done()
