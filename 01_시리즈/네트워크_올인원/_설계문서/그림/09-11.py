"""09-11 혼잡 제어 알고리즘. 값은 _examples/09-10/cwnd.sh로 잰 것이에요."""
from importlib import import_module

from netfig import Net

graph = import_module("09-10").graph

f = Net("09-11", "대표", "유실이 1% 있는 20Mbit/s 회선에서", 0, "Reno와 CUBIC은 1에서 4Mbit/s, BBR은 13에서 19Mbit/s가 나왔어요")
f.bars(70, [("Reno", 3, "2~4Mbit/s", "rest"), ("CUBIC", 2, "1~3Mbit/s", "rest"), ("BBR", 16, "13~19Mbit/s", "good")], 20, x=100, w=530, h=36, gap=12)
f.done()

f = Net("09-11", "세제곱", "CUBIC의 혼잡 창", 0, "146에서 막힌 뒤 102로 줄고, 124 근처에서 3초쯤 평평하게 머물다가, 142까지 빨리 올라가 다시 막혀요")
CUBIC = [(0, 102), (.27, 107), (.77, 114), (1.28, 118), (1.79, 122), (2.3, 124), (2.8, 124), (3.31, 124), (3.82, 124), (4.33, 124), (4.83, 124), (5.34, 126), (5.85, 128), (6.36, 131), (6.86, 136), (7.37, 142), (7.6, 146), (7.88, 103), (8.39, 113), (8.9, 124)]
at = graph(f, [(t, v - 90) for t, v in CUBIC], 62, 0, ((12, "102"), (34, "124"), (56, "146")), (0, 2, 4, 6, 8), 9)
f.text(at(.9, 0)[0], at(0, 14)[1], "빨리", 14, "main", True); f.text(at(3.5, 0)[0], at(0, 38)[1], "조심조심", 14, "main", True, "middle")
f.text(at(6.2, 0)[0], at(0, 30)[1], "다시 빨리", 14, "main", True); f.text(at(7.5, 0)[0], at(0, 58)[1], "막힘", 14, "bad", True, "end")
f.done()

f = Net("09-11", "목표", "같은 길에 띄워 두는 양", 0, "BBR은 길 위만 채우고, CUBIC은 줄이 넘칠 때까지 채워요")
f.text(150, 84, "길 위 86개", 14, "good", True); f.text(490, 84, "줄 60개", 14, "shared", True)
for y, name, q in ((96, "BBR", 0), (152, "CUBIC", 1)):
    f.text(24, y + 26, name, 16, "plain", True); f.box(110, y, 330, 42, "", tone="good")
    if q: f.box(444, y, 230, 42, "", tone="shared")
    else: f.box(444, y, 230, 42, "비워 둠", tone="rest", size=15)
f.done()

f = Net("09-11", "표시", "버리지 않고 표시해요", 0, "라우터가 표시를 CE로 바꾸면 받는 쪽이 ACK의 ECE로 알리고, 보내는 쪽은 창을 줄여요")
f.box(24, 84, 130, 64, "보내는 쪽", "창을 줄임", tone="main"); f.box(296, 84, 130, 64, "라우터", "줄이 길어짐", tone="shared"); f.box(566, 84, 130, 64, "받는 쪽", tone="good")
f.arrow(158, 104, 292, 104, "ECT", tone="main"); f.arrow(430, 104, 562, 104, "CE", tone="shared")
f.line(631, 152, 631, 186, "good", width=2); f.line(631, 186, 89, 186, "good", width=2); f.arrow(89, 186, 89, 153, "", tone="good"); f.text(360, 178, "ACK에 ECE", 15, "good", True, "middle")
f.done()

f = Net("09-11", "지연", "둘 다 18Mbit/s일 때의 왕복 시간", 0, "길 자체는 50ms이고, CUBIC은 평균 83ms, BBR은 평균 57ms였어요")
f.bars(70, [("길 자체", 50, "50ms", "rest"), ("BBR", 57, "57ms", "good"), ("CUBIC", 83, "83ms", "shared")], 100, x=100, w=530, h=34, gap=12)
f.done()
