"""30-40 장애 Kubernetes Service 연결 실패. 수와 시각은 _examples/30-40에서 2026-12-25에 잰 것이에요(k3s 1.37, 대여 Pod 셋, 배치 Pod 하나)."""
from netfig import Net

f = Net("30-40", "대표", "app: bikes를 고르면 넷이 잡혀요", 306, "배치에도 같은 이름표가 붙어 있어서 서비스의 목록에 들어왔어요. 요청 40번 가운데 10번이 거절됐어요")
f.box(24, 148, 176, 74, "서비스 bikes", sub="app: bikes", tone="main", size=18)
for i in range(3):
    y = 68 + i * 54; f.box(400, y, 160, 44, "대여", tone="good", size=17); f.arrow(204, 185, 394, y + 22, ""); f.text(576, y + 28, "됨", 16, "good", True)
f.box(400, 236, 160, 44, "통계 배치", tone="bad", size=17); f.arrow(204, 185, 394, 258, ""); f.text(576, 264, "거절", 16, "bad", True)
f.done()

f = Net("30-40", "고치는_차례", "이름표를 좁히는 차례", 0, "켜지는 데 5초 걸리는 앱이에요. 서비스를 먼저 좁히면 새 이름표가 붙은 Pod이 준비될 때까지 목록이 비어요. Pod에 먼저 붙이면 오래 걸려도 모두 거절되는 때는 없어요")
f.spans(80, [("서비스부터", [(0, 3, "일부", "shared"), (3, 8, "모두 거절", "bad"), (8, 26, "모두 됨", "good")]),
             ("Pod부터", [(0, 21, "일부 거절", "shared"), (21, 26, "모두 됨", "good")])], end=26, x=130, w=556, h=44, gap=14, ticks=[0, 5, 10, 15, 20, 25], unit="초")
f.done()

f = Net("30-40", "이름표", "app: bikes가 있으면 골라요", 0, "배치에는 이름표가 하나 더 있지만, 서비스는 적힌 것이 있는지만 봐요")
f.grid(100, [("대여", [("app: bikes", "good"), ("", "plain"), ("고름", "good")]), ("통계 배치", [("app: bikes", "good"), ("job: report", "shared"), ("고름", "bad")]), ("정산", [("app: pay", "plain"), ("", "plain"), ("안 고름", "plain")])],
       heads=["붙은 이름표", "더 붙은 것", "서비스 bikes"], x=130, w=556, h=44, size=16)
f.done()
