"""26-07 CoreDNS와 서비스 탐색. 값은 _examples/26-07에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("26-07", "대표", "정산이 bikes를 부르면", 0, "먼저 CoreDNS에게 이름을 물어 서비스의 주소를 받고, 그 주소로 연결해요")
f.box(24, 104, 150, 60, "정산 Pod", tone="main", size=15)
f.box(500, 66, 196, 50, "CoreDNS", sub="10.43.0.10", tone="plan", size=15)
f.box(500, 152, 196, 50, "대여 서비스", sub="10.43.71.251", tone="good", size=15)
f.arrow(174, 118, 500, 84, tone="plan"); f.text(300, 86, "bikes?", 14, "plan", True, "middle")
f.arrow(500, 102, 174, 134, tone="plan", dashed=True); f.text(360, 134, "10.43.71.251", 14, "plan", True, "middle")
f.arrow(174, 152, 500, 178, tone="good"); f.text(300, 186, "GET /", 14, "good", True, "middle")
f.done()

f = Net("26-07", "같은_곳", "CoreDNS 둘 중 노드 2의 것이 멈췄을 때", 0, "같은 포트로 다시 물어서 다시 멈춘 곳으로 가고, 실패할 때까지 5초에서 20초가 걸려요")
f.grid(92, rows=[("0초", [("40048", "main"), ("노드 2", "bad"), ("답 없음", "rest")]), ("5초", [("40048", "main"), ("노드 2", "bad"), ("답 없음", "rest")]), ("10초", [("49277", "shared"), ("노드 2", "bad"), ("답 없음", "rest")]), ("15초", [("49277", "shared"), ("노드 2", "bad"), ("답 없음", "rest")])],
       heads=["보낸 포트", "규칙이 고른 곳", "결과"], x=120, w=576, h=40, size=15)
f.done()

f = Net("26-07", "두_길", "노드마다 저장소를 두면", 0, "없을 때는 규칙과 연결 추적을 지나 CoreDNS로 가고, 있을 때는 노드 안에서 끝나거나 TCP로 가요")
f.text(24, 92, "없을 때", 15, "plain", True)
f.box(120, 66, 110, 46, "Pod", tone="main", size=15); f.arrow(230, 89, 270, 89, tone="rest")
f.box(270, 66, 190, 46, "규칙과 연결 추적", tone="shared", size=15); f.arrow(460, 89, 560, 89, tone="rest"); f.text(510, 80, "UDP", 13, "rest", True, "middle")
f.box(560, 66, 136, 46, "CoreDNS", tone="plan", size=15)
f.text(24, 160, "있을 때", 15, "plain", True)
f.box(120, 134, 110, 46, "Pod", tone="main", size=15); f.arrow(230, 157, 270, 157, tone="good")
f.box(270, 134, 190, 46, "노드의 저장소", tone="good", size=15); f.arrow(460, 157, 560, 157, tone="rest", dashed=True); f.text(510, 148, "TCP", 13, "rest", True, "middle")
f.box(560, 134, 136, 46, "CoreDNS", tone="plan", size=15)
f.done()

f = Net("26-07", "먼저_묻기", "만들기 전에 물은 이름", 0, "서비스는 3초에 만들어졌지만 저장된 없다는 답이 끝나는 5.3초에야 찾아요")
f.spans(66, [("앱이 받은 답", [(0, 5.3, "없음", "bad"), (5.3, 8, "10.43.244.183", "good")]), ("서비스", [(3, 8, "있어요", "main")])], 8, x=130, w=560, h=40, gap=14, ticks=[0, 2, 4, 6, 8], unit="초")
f.done()
