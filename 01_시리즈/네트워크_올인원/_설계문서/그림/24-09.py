"""24-09 Network Namespace와 veth와 Bridge. 값은 _examples/24-09에서 2026-12-24에 본 것이에요(커널 6.18, iproute2 6.1)."""
from netfig import Net

f = Net("24-09", "대표", "컨테이너 둘이 있는 서버의 안쪽", 0, "서버 안에 c1(172.18.0.2)과 c2(172.18.0.3)가 있고, veth 선으로 br0(172.18.0.1) 스위치에 이어져요. 바깥으로는 서버의 eth0(10.0.10.87)에서 주소를 바꿔 나가요")
f.panel(24, 62, 552, 204, "서버", "rest")
for y, n, ip in [(104, "c1", "172.18.0.2"), (186, "c2", "172.18.0.3")]:
    f.box(44, y, 140, 58, n, sub=ip, tone="main", size=17)
f.box(262, 145, 126, 58, "br0", sub="172.18.0.1", tone="plan", size=17); f.box(440, 145, 120, 58, "eth0", sub="10.0.10.87", tone="shared", size=17)
f.line(184, 133, 262, 165, "main", width=3); f.line(184, 215, 262, 183, "main", width=3); f.text(226, 136, "veth", 14, "main", True, "middle"); f.text(226, 222, "veth", 14, "main", True, "middle")
f.line(388, 174, 440, 174, "rest", width=3); f.text(414, 164, "NAT", 14, "shared", True, "middle")
f.line(560, 174, 612, 174, "rest", width=3); f.box(612, 145, 84, 58, "바깥", tone="rest", size=16)
f.done()

f = Net("24-09", "단계", "하나씩 더할 때마다 갈 수 있는 곳이 늘어요", 0, "네트워크 공간만 있으면 아무 데도 못 가고, veth를 이으면 서버까지, 스위치를 더하면 이웃까지, 주소 변환을 더하면 바깥까지 가요")
yes, no = ("돼요", "good"), ("안 돼요", "bad")
f.grid(82, [("공간만 만듦", [no, no, no]), ("veth로 이음", [yes, no, no]), ("스위치를 더함", [yes, yes, no]), ("기본 경로와 NAT", [yes, yes, yes])], ["서버", "이웃", "바깥"], 160, 536, h=40)
f.done()

f = Net("24-09", "짝", "이름 뒤의 숫자가 선의 반대쪽이에요", 0, "c1의 2번 카드 eth0은 @if3이라 서버의 3번 카드가 짝이고, 서버의 3번 카드 v1은 @if2라 c1의 2번 카드가 짝이에요")
f.text(150, 82, "c1에서", 15, "rest", True, "middle"); f.text(570, 82, "서버에서", 15, "rest", True, "middle")
f.box(24, 94, 252, 50, "2: eth0@if3", tone="main", size=18); f.box(444, 94, 252, 50, "3: v1@if2", tone="plan", size=18)
f.line(276, 119, 444, 119, "rest", width=3); f.text(360, 109, "veth", 14, "rest", True, "middle")
f.done()
