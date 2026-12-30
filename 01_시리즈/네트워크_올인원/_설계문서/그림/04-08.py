"""04-08 VLAN과 802.1Q. 바이트는 15절 실습에서 잡은 값이에요."""
from importlib import import_module

from netfig import Net

bytesbar = import_module("04-01").bytesbar

f = Net("04-08", "대표", "스위치는 하나, 구역은 둘", 0, "스위치 하나에 꽂혀 있어도 A의 브로드캐스트는 같은 VLAN 10의 B에게만 가요")
f.box(24, 150, 672, 50, "스위치 한 대", tone="plain", size=17)
for x, n, v, t in ((40, "A", "VLAN 10", "main"), (212, "B", "VLAN 10", "main"), (384, "C", "VLAN 20", "shared"), (556, "D", "VLAN 20", "shared")):
    f.box(x, 72, 124, 56, n, v, tone=t, size=17); f.line(x + 62, 128, x + 62, 150, t, False)
f.box(40, 222, 296, 42, "A의 브로드캐스트가 닿는 곳", tone="main", size=15); f.empty(384, 222, 296, 42, "안 닿음")
f.done()

f = Net("04-08", "태그", "출발지 MAC 뒤에 4바이트를 끼워요", 0, "TPID 16비트, PCP 3비트, DEI 1비트, VID 12비트예요")
f.fields(80, [[("TPID", 16, "0x8100", "plan"), ("PCP", 3, "우선", "shared"), ("", 1, "", "rest"), ("VID", 12, "VLAN 번호", "main")]], bits=32)
f.text(24 + 672 * 19.5 / 32, 146, "DEI", 13, "rest", True, "middle")
f.done()

f = Net("04-08", "두종류", "번호표는 스위치 사이에서만 붙어요", 0, "A에서 스위치 1까지, 스위치 2에서 B까지는 태그가 없고 스위치 사이의 트렁크에만 태그가 있어요")
for x, n, t in ((24, "A", "main"), (202, "스위치 1", "plain"), (418, "스위치 2", "plain"), (596, "B", "main")): f.box(x, 92, 100, 60, n, tone=t, size=16)
f.arrow(126, 122, 200, 122, tone="rest"); f.arrow(304, 122, 416, 122, tone="plan"); f.arrow(520, 122, 594, 122, tone="rest")
f.text(163, 110, "태그 없음", 13, "rest", anchor="middle"); f.text(360, 110, "태그 10", 14, "plan", True, "middle"); f.text(557, 110, "태그 없음", 13, "rest", anchor="middle")
f.text(163, 180, "액세스", 15, "main", True, "middle"); f.text(360, 180, "트렁크", 15, "plan", True, "middle"); f.text(557, 180, "액세스", 15, "main", True, "middle")
f.done()

f = Net("04-08", "라우팅", "두 VLAN을 잇는 두 가지 방법", 0, "라우터를 트렁크로 이으면 같은 케이블을 두 번 지나고, L3 스위치는 스위치 안에서 라우팅해요")
f.panel(24, 66, 326, 190, "라우터를 트렁크로", "shared"); f.box(110, 100, 154, 46, "라우터", tone="shared", size=16); f.box(110, 190, 154, 46, "스위치", tone="plain", size=16)
f.arrow(170, 190, 170, 148, tone="main"); f.arrow(204, 148, 204, 190, tone="shared"); f.text(160, 174, "10", 14, "main", True, "end"); f.text(214, 174, "20", 14, "shared", True)
f.panel(370, 66, 326, 190, "L3 스위치", "good"); f.box(390, 104, 286, 132, "", tone="plain"); f.box(408, 120, 116, 46, "VLAN 10", tone="main", size=15); f.box(542, 120, 116, 46, "VLAN 20", tone="shared", size=15); f.box(408, 184, 250, 38, "안에서 라우팅", tone="good", size=15)
f.done()

f = Net("04-08", "표", "VLAN과 MAC을 함께 봐요", 0, "MAC 주소만이 아니라 VLAN과 MAC의 짝으로 구멍을 찾아요")
f.match(86, [("VLAN 10", "…:53:0a", "1번 구멍", "main"), ("VLAN 10", "…:53:0b", "2번 구멍", "main"), ("VLAN 20", "…:53:0c", "3번 구멍", "shared")], heads=("구역", "MAC", "내보낼 곳"), widths=(170, 250, 200), mono=False)
f.done()

f = Net("04-08", "바이트", "번호표만큼 4바이트 늘었어요", 0, "19바이트 프레임에 4바이트 태그가 끼어 23바이트가 됐어요")
f.text(24, 78, "없을 때", 14, "plain", True); bytesbar(f, 88, 46, [("MAC 두 개", 12, "main"), ("종류", 2, "rest"), ("hello", 5, "good")], x=24, w=555)
f.text(24, 164, "있을 때", 14, "plain", True); bytesbar(f, 174, 46, [("MAC 두 개", 12, "main"), ("81 00 00 0a", 4, "plan"), ("종류", 2, "rest"), ("hello", 5, "good")], x=24, w=672)
f.done()
