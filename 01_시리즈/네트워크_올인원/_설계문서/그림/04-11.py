"""04-11 MTU와 Jumbo Frame. ping의 결과는 15절 실습에서 본 값이에요."""
from importlib import import_module

from netfig import Net

bytesbar = import_module("04-01").bytesbar

f = Net("04-11", "대표", "보내는 쪽은 9001, 받는 쪽은 1500", 0, "작은 요청과 TCP는 도착하지만 큰 UDP는 아무 말 없이 사라져요")
f.match(86, [("작은 요청", "200바이트", "도착", "good"), ("TCP", "1460바이트씩으로 맞춤", "도착", "good"), ("UDP", "8,000바이트 그대로", "사라짐", "bad")], heads=("무엇을", "크기", "결과"), widths=(150, 290, 180), mono=False)
f.done()

f = Net("04-11", "패킷수", "10Gbit/s를 채우는 초당 패킷 수", 0, "MTU 1500이면 약 81만 개, 9001이면 약 14만 개예요")
f.bars(80, [("MTU 1500", 81.3, "81만 개", "bad"), ("MTU 9001", 13.8, "14만 개", "good")], most=81.3, x=130, w=470, h=36)
f.done()

f = Net("04-11", "크기", "MTU는 IP부터, MSS는 데이터만", 0, "프레임 1518바이트 안에 IP 패킷 1500바이트, 그 안에 TCP 데이터 1460바이트가 있어요")
f.panel(24, 66, 672, 190, "프레임 1518", "rest")
f.panel(120, 100, 488, 138, "MTU 1500", "main"); f.text(72, 176, "Ethernet", 13, "rest", True, "middle"); f.text(72, 194, "14", 13, "rest", anchor="middle"); f.text(652, 176, "FCS", 13, "rest", True, "middle"); f.text(652, 194, "4", 13, "rest", anchor="middle")
f.box(136, 144, 70, 72, "IP", "20", tone="main", size=15); f.box(214, 144, 70, 72, "TCP", "20", tone="shared", size=15); f.box(292, 144, 300, 72, "데이터", "MSS 1460", tone="good", size=17)
f.done()

f = Net("04-11", "경로", "가장 낮은 곳이 한계예요", 0, "9001, 1500, 9001인 링크를 지나면 1500까지만 지나가요")
for x, w, h, v, t in ((24, 220, 120, "9001", "main"), (250, 220, 34, "1500", "bad"), (476, 220, 120, "9001", "main")): f.box(x, 204 - h, w, h, v, tone=t, size=17)
f.arrow(30, 224, 690, 224, tone="bad"); f.text(360, 246, "지나갈 수 있는 크기 1500", 15, "bad", True, "middle")
f.done()

f = Net("04-11", "덧싸기", "VXLAN이 앞에 붙이는 50바이트", 0, "바깥 IP 20, UDP 8, VXLAN 8, 안쪽 Ethernet 14바이트예요")
bytesbar(f, 80, 56, [("바깥 IP 20", 20, "main"), ("UDP 8", 8, "shared"), ("VXLAN 8", 8, "plan"), ("안쪽 Ethernet 14", 14, "rest")])
f.done()

f = Net("04-11", "ping", "받는 쪽을 1500으로 낮추면", 0, "9001바이트 ping은 b의 MTU가 9001이면 성공, 1500이면 오류 없이 100% 손실이에요")
f.match(86, [("b의 MTU 9001", "9001바이트", "성공", "good"), ("b의 MTU 1500", "9001바이트", "100% 손실", "bad"), ("b의 MTU 1500", "128바이트", "성공", "good")], heads=("받는 쪽", "패킷", "결과"), widths=(190, 240, 190), mono=False)
f.done()
