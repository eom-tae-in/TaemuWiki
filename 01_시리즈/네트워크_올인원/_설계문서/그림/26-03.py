"""26-03 Overlay와 Underlay. 주소와 크기, 속도는 _examples/26-03에서 2026-12-25에 본 것이에요(k3s 1.37.4, Flannel vxlan과 host-gw)."""
from netfig import Net

f = Net("26-03", "대표", "노드 사이의 선에서 본 같은 패킷", 0, "Overlay는 Pod의 패킷을 노드의 주소가 적힌 겉봉투에 넣어 보내고, Underlay는 Pod의 패킷을 그대로 보내요")
f.text(24, 126, "Overlay", 17, "plain", True)
f.panel(130, 62, 566, 116, "겉봉투", "shared"); f.text(682, 86, "172.28.89.11 → 172.28.89.12", 15, "shared", True, "end", code=True)
f.box(160, 104, 506, 56, "10.42.0.3 → 10.42.1.3", sub="Pod의 패킷", tone="main")
f.text(24, 232, "Underlay", 17, "plain", True)
f.box(160, 198, 506, 56, "10.42.0.3 → 10.42.1.3", sub="Pod의 패킷", tone="main")
f.done()

f = Net("26-03", "크기", "ping 하나의 크기", 0, "Underlay는 98바이트 그대로, Overlay는 겉봉투 50바이트가 앞에 붙어 148바이트예요")
f.fields(64, [[("50", 50, "겉봉투", "shared"), ("98", 98, "원래 패킷", "main")]], x=130, w=560, bits=148, h=50, ruler=False)
f.fields(128, [[("98", 98, "원래 패킷", "main")]], x=130, w=560, bits=148, h=50, ruler=False)
f.text(24, 94, "Overlay", 15, "plain", True); f.text(24, 158, "Underlay", 15, "plain", True)
f.done()

O = ("돼요", "good"); X = ("침묵", "plan")
f = Net("26-03", "막힘", "노드 사이의 UDP 8472만 막으면", 0, "노드끼리 ping과 같은 노드의 Pod은 되고, 다른 노드의 Pod은 침묵이고, 서비스는 되다 안 되다 해요")
f.grid(82, [("노드 상태", [("Ready", "good")]), ("노드끼리 ping", [O]), ("같은 노드의 Pod", [O]), ("다른 노드의 Pod", [X]), ("서비스 이름으로", [("가끔만 돼요", "bad")])], ["결과"], 230, 300, h=36)
f.done()

f = Net("26-03", "지름길", "패킷이 노드 안에서 지나는 곳", 0, "보통은 가상 케이블, 스위치, 방화벽 규칙, 길 찾기를 지나 카드로 나가고, eBPF는 가상 케이블에서 카드로 바로 넘겨요")
y = 76
f.text(24, y + 27, "보통", 15, "plain", True)
for x, w, t in [(110, 84, "Pod"), (214, 84, "cni0"), (318, 116, "방화벽 규칙"), (454, 100, "길 찾기"), (574, 116, "노드의 카드")]: f.box(x, y, w, 44, t, tone="main" if x == 110 else ("good" if x == 574 else "rest"), size=15)
for a, b in [(194, 214), (298, 318), (434, 454), (554, 574)]: f.arrow(a, y + 22, b, y + 22, tone="rest")
y = 144
f.text(24, y + 27, "eBPF", 15, "plain", True)
f.box(110, y, 84, 44, "Pod", tone="main", size=15); f.box(214, y, 160, 44, "eBPF 프로그램", tone="shared", size=15); f.box(574, y, 116, 44, "노드의 카드", tone="good", size=15)
f.arrow(194, y + 22, 214, y + 22, tone="rest"); f.arrow(374, y + 22, 574, y + 22, tone="shared")
f.done()

f = Net("26-03", "큰_것만", "가는 길이 1,400바이트까지만 나르면", 0, "작은 파일은 다 받고, 큰 파일은 상태 코드 200만 받고 내용은 한 바이트도 못 받아요")
f.grid(92, [("100바이트 파일", [("200", "good"), ("100바이트", "good")]), ("20,000바이트 파일", [("200", "good"), ("0바이트", "bad")])], ["상태 코드", "받은 내용"], 230, 400, h=40)
f.done()

f = Net("26-03", "속도", "초당 보낸 양 (한 컴퓨터 안의 노드 둘, 기가비트)", 0, "같은 노드는 두 방식이 비슷하고, 다른 노드로 가면 Overlay가 조금 느려요")
f.bars(66, [("같은 노드, Overlay", 15.3, "15.2, 15.3", "main"), ("같은 노드, Underlay", 15.95, "15.6, 16.3", "main"), ("다른 노드, Overlay", 10.95, "10.5, 11.4", "shared"), ("다른 노드, Underlay", 13.85, "13.5, 14.2", "good")], 16.3, x=210, w=380)
f.done()
