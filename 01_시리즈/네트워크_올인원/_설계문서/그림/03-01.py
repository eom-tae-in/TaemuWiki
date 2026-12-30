"""03-01 신호와 비트 전송. 물결의 모양은 _examples/03-01/LineCode.java의 규칙과 같아요."""
import math
from netfig import Net

def nrz(b): return [int(c) for c in b]
def manchester(b): return [v for c in b for v in ((0, 1) if c == "1" else (1, 0))]
def mlt3(b):
    at, out = 0, []
    for c in b:
        at = (at + (c == "1")) % 4; out.append((.5, 1, .5, 0)[at])
    return out
def pam4(b): return [(n ^ (n >> 1)) / 3 for n in (int(b[i:i + 2], 2) for i in range(0, len(b), 2))]   # 그레이 부호
H1 = "0100100000110001"

f = Net("03-01", "대표", "0이 이어지면 박자를 잃어요", 0, "비트 0100000 가운데 NRZ는 평평해서 0이 몇 개인지 셀 수 없고 맨체스터는 비트마다 변해요")
B = "01000001"
for i in range(9): f.line(150 + i * 66, 92, 150 + i * 66, 148, "rest", True, 1); f.line(150 + i * 66, 174, 150 + i * 66, 226, "rest", True, 1)
for i, c in enumerate(B): f.text(183 + i * 66, 84, c, 16, "rest", True, "middle")
f.text(24, 128, "NRZ", 16, "bad", True); f.steps(150, 104, 66, 40, nrz(B), "bad"); f.text(24, 206, "맨체스터", 16, "good", True); f.steps(150, 180, 33, 40, manchester(B), "good")
f.text(414, 166, "몇 개였죠?", 15, "bad", True, "middle")
f.done()

f = Net("03-01", "해석", "흔들려도 가까운 쪽으로 읽어요", 0, "선을 지난 신호는 뭉개지고 흔들리지만 가운데 선보다 위면 1, 아래면 0으로 읽어 깨끗하게 다시 만들어요")
B = "10110"; noise = (.12, -.1, .08, -.14, .1, .05, -.08, .13, -.05, .09)
f.text(24, 112, "받은 신호", 15, "shared", True); level = 0; pts = []
for i, c in enumerate(B):
    for k in range(12):
        level += (int(c) - level) * .28; pts.append((150 + (i * 12 + k) * 9, 82 + 50 * (1 - level) + 12 * noise[(i * 12 + k) % 10]))
f.curve(pts, "shared", 2.5); f.line(150, 107, 690, 107, "rest", True, 1.5)
f.text(24, 194, "다시 만든 신호", 15, "good", True); f.steps(150, 166, 108, 44, nrz(B), "good")
for i, c in enumerate(B): f.text(204 + i * 108, 240, c, 16, "good", True, "middle")
f.done()

f = Net("03-01", "높이", "높이를 네 가지로 쓰면 절반 만에 끝나요", 0, "비트 01001000을 두 높이로는 기호 8개, 네 높이로는 기호 4개로 보내요")
B = "01001000"
f.text(24, 104, "두 높이", 16, "main", True); f.text(24, 126, "기호 8개", 14, "rest"); f.steps(150, 80, 66, 48, nrz(B), "main")
for i, c in enumerate(B): f.text(183 + i * 66, 148, c, 14, "rest", False, "middle")
f.text(24, 194, "네 높이", 16, "good", True); f.text(24, 216, "기호 4개", 14, "rest"); f.steps(150, 172, 66, 48, pam4(B), "good")
for i in range(4): f.text(183 + i * 66, 240, B[i * 2:i * 2 + 2], 14, "rest", False, "middle"); f.line(150, 172 + i * 16, 414, 172 + i * 16, "rest", True, .7)
f.done()

f = Net("03-01", "변조", "물결의 세 가지를 바꿔요", 0, "비트 101을 높이, 빠르기, 시작 위치로 나타내요")
for i, c in enumerate("101"): f.text(290 + i * 160, 82, c, 16, "rest", True, "middle")
for r, (n, m, t) in enumerate((("높이", "ASK", "main"), ("빠르기", "FSK", "shared"), ("시작 위치", "PSK", "good"))):
    y = 122 + r * 66; f.text(24, y, n, 16, t, True); f.text(24, y + 20, m, 13, "rest"); pts = []
    for i, c in enumerate("101"):
        for k in range(80):
            u = k / 80; amp, turn, start = 22, 4, 0
            if r == 0: amp = 22 if c == "1" else 7
            if r == 1: turn = 6 if c == "1" else 3
            if r == 2: start = 0 if c == "1" else math.pi
            pts.append((210 + (i + u) * 160, y - amp * math.sin(2 * math.pi * turn * u + start)))
    f.curve(pts, t, 2)
for i in range(4): f.line(210 + i * 160, 92, 210 + i * 160, 284, "rest", True, 1)
f.done()

f = Net("03-01", "점", "모양이 많으면 간격이 좁아요", 0, "QPSK는 점 4개로 2비트, 16-QAM은 점 16개로 4비트, 64-QAM은 점 64개로 6비트를 담아요")
for x, n, name, b, t in ((40, 2, "QPSK", "2비트", "good"), (275, 4, "16-QAM", "4비트", "shared"), (510, 8, "64-QAM", "6비트", "bad")):
    f.box(x, 70, 170, 170, "", tone="plain"); gap = 140 / (n - 1)
    for i in range(n):
        for j in range(n): f.dot(x + 15 + i * gap, 85 + j * gap, 5 if n < 8 else 3.5, t)
    f.text(x + 85, 264, f"{name}  {b}", 15, t, True, "middle")
f.done()

f = Net("03-01", "네_방식", "같은 비트, 네 가지 물결", 0, "H1의 16비트를 NRZ, 맨체스터, MLT-3, PAM4로 그린 것이에요. 기호의 수는 16, 32, 16, 8이에요")
for i, c in enumerate(H1): f.text(204 + i * 32, 82, c, 14, "rest", True, "middle"); f.line(188 + i * 32, 92, 188 + i * 32, 330, "rest", True, .7)
for r, (n, m, lv, u, t) in enumerate((("NRZ", "기호 16, 변화 7", nrz(H1), 32, "bad"), ("맨체스터", "기호 32, 변화 24", manchester(H1), 16, "shared"), ("MLT-3", "기호 16, 변화 5", mlt3(H1), 32, "main"), ("PAM4", "기호 8, 변화 6", pam4(H1), 64, "good"))):
    y = 100 + r * 60; f.text(24, y + 16, n, 16, t, True); f.text(24, y + 36, m, 13, "rest"); f.steps(188, y, u, 40, lv, t)
f.done()

f = Net("03-01", "MLT3", "세 높이를 돌면 물결이 절반만큼 느려요", 0, "가장 자주 변할 때 두 높이는 기호 둘에 한 바퀴, MLT-3는 기호 넷에 한 바퀴예요")
for i in range(9): f.line(170 + i * 64, 76, 170 + i * 64, 236, "rest", True, .8)
f.text(24, 98, "두 높이", 16, "bad", True); f.text(24, 120, "62.5MHz", 14, "rest"); f.steps(170, 78, 64, 50, [0, 1] * 4, "bad")
f.text(24, 196, "MLT-3", 16, "good", True); f.text(24, 218, "31.25MHz", 14, "rest"); f.steps(170, 176, 64, 50, [.5, 1, .5, 0] * 2, "good")
f.line(170, 146, 298, 146, "bad", False, 3); f.text(234, 164, "한 바퀴", 13, "bad", True, "middle"); f.line(170, 246, 426, 246, "good", False, 3); f.text(298, 266, "한 바퀴", 13, "good", True, "middle")
f.done()
