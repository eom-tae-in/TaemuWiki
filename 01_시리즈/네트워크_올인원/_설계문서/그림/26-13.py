"""26-13 외부 요청이 Pod에 도달하기까지. 값은 _examples/26-13에서 2026-12-25에 본 것이에요. 두_방식은 AWS 문서의 설명이에요."""
from netfig import Net

f = Net("26-13", "대표", "손님의 요청이 앱에 닿기까지", 0, "노드의 문에서 받는 곳과 보낸 곳이 모두 바뀌고, 프록시에서 새 연결이 시작돼요")
for x, name, tone in [(70, "손님", "main"), (262, "노드 1의 문", "shared"), (454, "프록시", "plan"), (596, "앱 (노드 2)", "good")]: f.box(x, 66, 100, 46, name, tone=tone, size=14)
f.arrow(170, 89, 260, 89, tone="main"); f.arrow(362, 89, 452, 89, tone="main"); f.arrow(554, 89, 594, 89, tone="plan")
f.grid(152, [("보낸 곳", [("172.28.89.100", "main"), ("10.42.0.1", "shared"), ("10.42.0.6", "plan")]),
            ("받는 곳", [("172.28.89.11", "main"), ("10.42.0.6", "shared"), ("10.42.1.4", "plan")])], ["들어올 때", "문을 지난 뒤", "프록시를 지난 뒤"], 96, 600, h=38, size=14)
f.done()

f = Net("26-13", "카드", "노드 1로 들어와 노드 2의 Pod까지 지나는 카드", 0, "Flannel은 일곱, Calico는 넷, Cilium은 다섯이에요. 봉투를 쓰는 둘은 봉투용 카드를 지나요")
f.text(221, 78, "노드 1", 14, "rest", True, "middle"); f.text(518, 78, "노드 2", 14, "rest", True, "middle"); f.line(352, 66, 352, 236, "rest", dashed=True)
y = 92
for name, tun, tail in [("Flannel", "flannel.1", ["cni0", "veth"]), ("Calico", "", ["cali"]), ("Cilium", "cilium_vxlan", [])]:
    f.text(24, y + 25, name, 15, "plain", True)
    x = 104
    for cards in ([("eth0", 56), (tun, 102), ("eth0", 56)], [("eth0", 56), (tun, 102)] + [(t, 56) for t in tail]):
        for c, w in cards:
            if c: f.box(x, y, w, 38, c, tone="shared" if c == tun else "main", size=13)
            elif name == "Calico": f.line(x, y + 19, x + w, y + 19, "main")
            x += w + 10
        x = 366
    y += 48
f.done()

f = Net("26-13", "시간", "한 번 부르는 데 걸린 시간 (가운데 값)", 0, "노드를 한 번 더 건너는 것은 0.1밀리초쯤, 프록시를 하나 더 두는 것은 0.7밀리초쯤 더 걸렸어요")
f.bars(66, [("앱이 있는 노드로", 1.13, "1.13ms", "good"), ("다른 노드로", 1.27, "1.27ms", "shared"), ("프록시를 거쳐", 2.00, "2.00ms", "plan")], 2.0, x=170, w=420)
f.done()

f = Net("26-13", "두_방식", "로드밸런서가 아는 주소", 0, "노드의 주소만 알면 노드의 문을 거쳐야 하고, Pod의 주소를 알면 바로 보내요")
for y, name, tone in [(66, "노드의 주소를 알 때 (instance)", "shared"), (176, "Pod의 주소를 알 때 (ip)", "good")]:
    f.panel(24, y, 672, 96, name, tone)
    f.box(40, y + 36, 150, 46, "로드밸런서", tone="main", size=14); f.box(530, y + 36, 150, 46, "Pod", sub="노드 2", tone="good", size=14)
    if tone == "shared":
        f.box(285, y + 36, 150, 46, "노드 1의 문", tone="shared", size=14); f.arrow(190, y + 59, 283, y + 59, tone="shared"); f.arrow(435, y + 59, 528, y + 59, tone="shared")
    else: f.arrow(190, y + 59, 528, y + 59, tone="good")
f.done()
