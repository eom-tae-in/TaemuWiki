"""25-05 Docker DNS와 Compose 네트워크. 결과는 _examples/25-05의 상자에서 2026-12-25에 본 것이에요(Docker 29.10.2, Compose 5.8.1)."""
from netfig import Net

f = Net("25-05", "대표", "이름은 Docker가 먼저 찾아요", 0, "api가 127.0.0.11에 이름을 물으면 Docker의 DNS가 같은 네트워크의 컨테이너 이름은 직접 답하고, 모르는 이름은 바깥 DNS로 넘겨요")
f.box(24, 118, 130, 56, "api", tone="main")
f.box(252, 106, 170, 80, "Docker의 DNS", sub="127.0.0.11", tone="shared")
f.arrow(154, 146, 252, 146, tone="main")
f.text(202, 134, "이름?", 14, "main", True, "middle")
f.box(520, 70, 176, 56, "db", sub="172.30.2.2", tone="good")
f.box(520, 166, 176, 56, "바깥 DNS", sub="192.0.2.53", tone="rest")
f.arrow(422, 128, 520, 98, tone="good"); f.arrow(422, 164, 520, 194, tone="rest", dashed=True)
f.text(462, 96, "아는 이름", 14, "good", True, "middle"); f.text(456, 206, "모르는 이름", 14, "rest", True, "middle")
f.done()

f = Net("25-05", "두_네트워크", "api만 두 네트워크에 있어요", 0, "front에는 nginx와 api가, back에는 api와 db가 있어요. nginx는 db의 이름도 못 찾고 닿지도 못해요")
f.panel(24, 66, 440, 150, "front", "main"); f.panel(256, 84, 440, 150, "back", "plan")
f.line(464, 84, 464, 216, "main", width=2); f.line(256, 216, 464, 216, "main", width=2)
f.box(48, 128, 160, 52, "nginx", tone="main"); f.box(280, 128, 160, 52, "api", tone="shared"); f.box(512, 128, 160, 52, "db", tone="plan")
f.arrow(208, 154, 280, 154, tone="main"); f.arrow(440, 154, 512, 154, tone="plan")
f.done()

f = Net("25-05", "옛_주소", "nginx는 처음 찾은 주소를 계속 써요", 0, "api를 다시 켜는 사이 다른 컨테이너가 172.30.1.2를 받았어요. nginx는 옛 주소로 보내서 엉뚱한 컨테이너가 답해요")
f.grid(82, [("켰을 때", [("172.30.1.2", "main"), ("api", "good"), ("172.30.1.2", "rest")]), ("api를 다시 켠 뒤", [("172.30.1.2", "main"), ("다른 컨테이너", "bad"), ("172.30.1.4", "rest")])], ["nginx가 기억한 주소", "그 주소의 주인", "api의 주소"], 170, 526, h=44)
f.done()
