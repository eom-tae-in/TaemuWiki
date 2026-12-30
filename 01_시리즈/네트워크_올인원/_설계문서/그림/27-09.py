"""27-09 VPN과 Direct Connect. 끊긴 시간과 크기는 _examples/27-01에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("27-09", "대표", "회사에서 VPC까지 두 길", 0, "인터넷 위에 암호로 싼 VPN 터널과, 따로 꽂은 전용선 Direct Connect")
f.box(24, 112, 140, 84, "회사", sub="172.16.0.0/16", tone="shared", size=16); f.box(556, 112, 140, 84, "VPC", sub="10.0.0.0/16", tone="main", size=16)
f.arrow(168, 134, 552, 134, tone="plan", dashed=True); f.arrow(168, 178, 552, 178, tone="good")
f.text(360, 98, "VPN: 인터넷 위의 암호 터널", 15, "plan", True, "middle"); f.text(360, 120, "1.25 Gbps, 오늘 바로", 13, "plan", False, "middle")
f.text(360, 204, "Direct Connect: 전용 케이블", 15, "good", True, "middle"); f.text(360, 226, "1에서 400 Gbps, 신청하고 기다림", 13, "good", False, "middle")
f.done()

f = Net("27-09", "포장", "싸는 만큼 안쪽이 작아져요", 0, "1,500바이트 가운데 54바이트를 포장이 써서 안쪽 패킷은 1,446바이트까지예요")
f.spans(74, [("보통", [(0, 1500, "내 패킷 1,500", "main")]), ("터널 속", [(0, 36, "", "plan"), (36, 1482, "내 패킷 1,446", "main"), (1482, 1500, "", "plan")])], end=1500, x=110, w=586, h=44, gap=16, ticks=[0, 500, 1000, 1500], unit="B", grid=False)
f.done()

f = Net("27-09", "끊기", "터널 하나가 끊겨도 3초", 0, "0.5초마다 보낸 ping. 터널 1이 끊기고 3초 뒤 터널 2로 이어졌어요")
f.spans(74, [("터널 1", [(0, 1, "", "main"), (1, 4, "답이 없어요", "bad")]), ("터널 2", [(4, 8, "이어져요", "good")])], end=8, x=110, w=586, h=40, gap=14, ticks=[0, 1, 4, 8], unit="초", grid=True)
f.done()
