"""05-05 서브네팅 연습 문제. 경계의 값은 05-03의 Cidr.java로 다시 계산해 확인했어요."""
from netfig import Net
from importlib import import_module

import_module("05-04").ruler("대표", "10.1.200.9/19의 셋째 옥텟", "32의 배수 0, 32, 64, 96, 128, 160, 192, 224 가운데 200은 192부터 223까지의 칸에 들어가요", list(range(0, 257, 32)), 192, 223, 200, "200", "05-05")

f = Net("05-05", "겹침", "작은 쪽이 통째로 들어 있어요", 0, "10.0.8.0/22는 셋째 옥텟 8부터 11, 10.0.10.0/23은 10부터 11이라 겹쳐요")
f.box(24, 66, 671, 46, "10.0.8.0/22", tone="main", size=16); f.box(362, 120, 333, 46, "10.0.10.0/23", tone="shared", size=16)
for i in range(4): f.text(24 + i * 169 + 80, 192, str(8 + i), 16, "plain", True, "middle")
f.done()
