"""26-10 트래픽 정책과 클라이언트 IP. 값은 _examples/26-10에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("26-10", "대표", "앱에게 손님이 누구로 보이나", 0, "어느 노드든 받는 Cluster에서는 노드의 주소가 보이고, 앱이 있는 노드만 받는 Local에서는 손님의 주소가 보여요")
for y, name, tone, node, seen, ok in [(66, "Cluster", "shared", "노드 1", "10.42.0.0", False), (172, "Local", "plan", "노드 2", "172.28.89.100", True)]:
    f.panel(24, y, 672, 92, name, tone)
    f.box(40, y + 34, 150, 46, "손님", sub="172.28.89.100", tone="main", size=14)
    f.arrow(190, y + 57, 262, y + 57, tone="main")
    f.box(262, y + 34, 100, 46, node, tone="rest", size=14)
    f.arrow(362, y + 57, 538, y + 57, tone="good" if ok else "bad")
    f.text(450, y + 48, seen, 14, "good" if ok else "bad", True, "middle", code=True)
    f.box(538, y + 34, 142, 46, "앱", sub="노드 2", tone="good", size=14)
f.done()

f = Net("26-10", "돌아가는_길", "노드 1이 주소를 안 바꾸면", 0, "손님은 노드 1에게 걸었는데 답은 처음 보는 Pod의 주소에서 와요. 손님은 이 답을 받아들이지 않아요")
f.box(24, 122, 140, 60, "손님", sub="172.28.89.100", tone="main", size=15)
f.box(290, 72, 150, 60, "노드 1", sub="172.28.89.11", tone="rest", size=15)
f.box(546, 122, 150, 60, "앱", sub="10.42.1.4", tone="shared", size=15)
f.arrow(164, 140, 288, 106, tone="main"); f.arrow(440, 106, 544, 140, tone="main")
f.line(546, 172, 362, 206, "bad", dashed=True); f.arrow(362, 206, 166, 172, tone="bad", dashed=True)
f.text(355, 230, "답을 보낸 곳: 10.42.1.4", 14, "bad", True, "middle")
f.done()

f = Net("26-10", "쏠림", "Local에서 Pod마다 받는 몫", 0, "두 노드에 똑같이 나눠 보내면, Pod이 하나뿐인 노드의 Pod이 나머지의 두 배를 받아요")
f.panel(24, 62, 326, 108, "노드 1: 절반", "plan"); f.panel(370, 62, 326, 108, "노드 2: 절반", "plan")
f.box(40, 98, 294, 56, "one", sub="50%", tone="bad", size=15)
f.box(386, 98, 142, 56, "two-a", sub="25%", tone="good", size=15); f.box(538, 98, 142, 56, "two-b", sub="25%", tone="good", size=15)
f.done()
