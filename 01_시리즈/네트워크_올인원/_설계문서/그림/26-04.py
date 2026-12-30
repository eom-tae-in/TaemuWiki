"""26-04 CNI 구현체 비교. Flannel, Calico, Cilium의 값은 _examples/26-04에서 2026-12-25에 본 것이고, Amazon VPC CNI는 AWS 문서의 값이에요."""
from netfig import Net

f = Net("26-04", "대표", "네 가지가 다른 곳", 0, "Flannel은 막는 기능이 없고, Calico는 iptables로, Cilium과 Amazon VPC CNI는 eBPF로 막아요. VPC CNI만 Pod에 VPC의 주소를 줘요")
c = 156
f.grid(92, [("Pod의 주소", [("클러스터 안", "main"), ("클러스터 안", "main"), ("클러스터 안", "main"), ("VPC", "good")]),
            ("노드 사이", [("봉투, 그대로", "plan"), ("봉투, 그대로", "plan"), ("봉투, 그대로", "plan"), ("그대로", "good")]),
            ("통신 막기", [("없어요", "bad"), ("iptables", "rest"), ("eBPF", "plan"), ("eBPF", "plan")])],
       ["Flannel", "Calico", "Cilium", "VPC CNI"], 130, 566, h=42, size=14)
f.done()

f = Net("26-04", "같은_노드", "같은 노드의 두 Pod 사이", 0, "Flannel은 스위치라 TTL이 그대로 64이고, Calico는 노드의 길 찾기, Cilium은 eBPF 프로그램을 지나 63이에요")
y = 66
for name, mid, tone, ttl in [("Flannel", "스위치 cni0", "rest", "64"), ("Calico", "노드의 길 찾기", "shared", "63"), ("Cilium", "eBPF 프로그램", "plan", "63")]:
    f.text(24, y + 27, name, 15, "plain", True)
    f.box(120, y, 90, 44, "Pod", tone="main", size=15); f.box(262, y, 170, 44, mid, tone=tone, size=15); f.box(484, y, 90, 44, "Pod", tone="main", size=15)
    f.arrow(210, y + 22, 262, y + 22, tone="rest"); f.arrow(432, y + 22, 484, y + 22, tone="rest")
    f.text(696, y + 27, "TTL " + ttl, 15, "good" if ttl == "64" else "shared", True, "end", code=True)
    y += 62
f.done()

f = Net("26-04", "막아_보기", "노드의 iptables로 정산 Pod을 막으면", 0, "Flannel과 Calico는 막히고, Cilium은 규칙에 하나도 안 걸리고 답이 와요")
f.grid(92, [("Flannel", [("막혀요", "bad"), ("2개", "rest")]), ("Calico", [("막혀요", "bad"), ("2개", "rest")]), ("Cilium", [("답이 와요", "good"), ("0개", "shared")])], ["다른 노드를 부르면", "규칙에 걸린 패킷"], 150, 440, h=40)
f.done()

f = Net("26-04", "속도", "다른 노드로 초당 보낸 양 (한 컴퓨터 안의 노드 둘, 기가비트)", 0, "제품이 달라도 봉투를 쓰면 11 안팎, 안 쓰면 13에서 15예요")
f.bars(66, [("Flannel, 봉투", 11.0, "10.5부터 11.6", "shared"), ("Cilium, 봉투", 11.5, "10.8부터 12.2", "shared"), ("Flannel, 그대로", 13.8, "13.4부터 14.2", "good"), ("Calico, 그대로", 13.1, "12.1부터 14.0", "good"), ("Cilium, 그대로", 14.6, "14.1부터 15.1", "good")], 15.1, x=180, w=380)
f.done()

f = Net("26-04", "주소_자리", "m5.large 하나의 주소 자리", 0, "네트워크 카드 셋에 주소가 열 개씩이고, 카드마다 하나는 카드의 것이라 Pod에게 줄 것은 27개예요")
y = 70
for n in range(3):
    f.text(24, y + 25, f"카드 {'가나다'[n]}", 15, "plain", True)
    for i in range(10): f.box(110 + i * 58, y, 50, 38, "카드" if i == 0 else "Pod", tone="rest" if i == 0 else "good", size=13)
    y += 50
f.done()
