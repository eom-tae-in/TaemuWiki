"""25-06 Docker와 방화벽 규칙. 결과는 _examples/25-06의 상자에서 2026-12-25에 본 것이에요(Docker 29.10.2, ufw)."""
from netfig import Net

f = Net("25-06", "대표", "컨테이너의 손님은 ufw의 문으로 오지 않아요", 0, "ufw로 들어오는 것을 막았어요. 서버의 프로그램 9000으로 가는 요청은 INPUT에서 ufw가 막고, 컨테이너의 80으로 가는 요청은 FORWARD에서 Docker가 먼저 허락해서 들어가요")
f.box(24, 126, 120, 60, "손님", tone="rest")
f.box(262, 72, 190, 60, "INPUT", sub="ufw가 지켜요", tone="bad"); f.box(262, 180, 190, 60, "FORWARD", sub="Docker가 허락해요", tone="good")
f.box(556, 72, 140, 60, "서버의 앱", sub="9000", tone="rest"); f.box(556, 180, 140, 60, "컨테이너", sub="80", tone="main")
f.arrow(144, 146, 262, 102, tone="bad"); f.arrow(144, 166, 262, 210, tone="good"); f.arrow(452, 210, 556, 210, tone="good")
f.text(504, 108, "막힘", 15, "bad", True, "middle"); f.text(504, 198, "통과", 15, "good", True, "middle")
f.done()

f = Net("25-06", "차례", "FORWARD 안의 차례와 도착한 패킷", 0, "손님의 요청 하나에 패킷 12개가 DOCKER-USER와 DOCKER-FORWARD에 도착했고, Docker가 허락하고 끝내서 ufw의 규칙에는 0개가 왔어요")
for x, name, sub, tone in [(24, "DOCKER-USER", "내 규칙", "plan"), (262, "DOCKER-FORWARD", "Docker의 규칙", "good"), (500, "ufw의 규칙", "차례가 안 와요", "rest")]:
    f.box(x, 72, 196, 60, name, sub=sub, tone=tone)
f.arrow(220, 102, 262, 102, tone="good"); f.arrow(458, 102, 500, 102, tone="rest", dashed=True)
for x, t, tone in [(122, "12개", "plan"), (360, "12개", "good"), (598, "0개", "rest")]:
    f.text(x, 158, t, 18, tone, True, "middle")
f.done()

f = Net("25-06", "두_방식", "Docker가 허락한 다음에 ufw를 보나요?", 0, "iptables 방식은 Docker가 허락하면 ufw를 안 보고 들어가고, nftables 방식은 ufw도 통과해야 해서 막혀요")
f.grid(82, [("iptables 방식", [("허락", "good"), ("안 봐요", "rest"), ("들어가요", "bad")]), ("nftables 방식", [("허락", "good"), ("막아요", "bad"), ("못 들어가요", "good")])], ["Docker의 규칙", "ufw의 규칙", "손님은"], 170, 526, h=44)
f.done()
