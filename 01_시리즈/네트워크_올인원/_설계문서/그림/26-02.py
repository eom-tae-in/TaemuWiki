"""26-02 Pod 네트워크와 CNI. 이름과 주소는 _examples/26-02에서 2026-12-25에 본 것이에요(k3s 1.37.4, Flannel)."""
from netfig import Net

f = Net("26-02", "대표", "노드 안의 배선", 0, "Pod마다 가상 케이블 하나로 노드의 스위치 cni0에 꽂혀 있고, 다른 노드로 갈 때는 노드의 길을 지나 eth0으로 나가요")
f.panel(24, 62, 520, 236, "노드 1", "rest")
for x, name, ip in [(44, "정산", "10.42.0.3"), (212, "대여", "10.42.0.4"), (380, "CoreDNS", "10.42.0.2")]:
    f.box(x, 98, 144, 56, name, sub=ip, tone="main"); f.line(x + 72, 154, x + 72, 196, "main", width=3)
f.box(44, 196, 480, 38, "cni0  스위치", tone="shared")
f.arrow(284, 234, 284, 258, tone="rest")
f.box(44, 258, 480, 30, "노드의 길 찾기", tone="rest", size=14)
f.box(572, 250, 124, 46, "노드 2", tone="good"); f.arrow(524, 273, 572, 273, tone="good")
f.text(130, 180, "가상 케이블", 13, "main", False)
f.done()

f = Net("26-02", "자리", "앱이 죽어도 주소는 그대로예요", 0, "Pod의 자리를 지키는 pause 컨테이너가 처음부터 끝까지 살아 있어서, 앱 컨테이너가 죽고 다시 켜져도 주소 10.42.0.3이 그대로예요")
f.spans(76, [("pause", [(0, 100, "10.42.0.3을 지켜요", "main")]), ("앱", [(4, 46, "첫 번째 앱", "good"), (54, 100, "다시 켜진 앱", "good")])], 100, x=110, w=570, h=38)
f.text(395, 184, "강제로 꺼짐", 13, "bad", True, "middle")
f.done()

f = Net("26-02", "두_길", "정산 Pod이 부르는 두 길", 0, "같은 노드면 cni0만 지나고 TTL이 64 그대로예요. 다른 노드면 두 노드의 길 찾기를 한 번씩 지나 TTL이 62가 돼요")
y = 76
f.text(24, y + 26, "같은 노드", 15, "plain", True)
for x, w, t, c in [(130, 90, "정산", "main"), (250, 90, "cni0", "shared"), (370, 90, "대여", "good")]: f.box(x, y, w, 42, t, tone=c, size=15)
f.arrow(220, y + 21, 250, y + 21, tone="rest"); f.arrow(340, y + 21, 370, y + 21, tone="rest"); f.text(696, y + 26, "TTL 64", 15, "plain", True, "end")
y = 140
f.text(24, y + 26, "다른 노드", 15, "plain", True)
for x, w, t, c in [(130, 64, "정산", "main"), (214, 64, "cni0", "shared"), (298, 76, "노드 1", "rest"), (394, 76, "노드 2", "rest"), (490, 64, "cni0", "shared"), (574, 58, "대여", "good")]: f.box(x, y, w, 42, t, tone=c, size=15)
for a, b in [(194, 214), (278, 298), (374, 394), (470, 490), (554, 574)]: f.arrow(a, y + 21, b, y + 21, tone="rest")
f.text(696, y + 26, "TTL 62", 15, "plain", True, "end")
f.done()
