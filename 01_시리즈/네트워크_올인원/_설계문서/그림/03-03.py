"""03-03 전송 매체."""
import math
from netfig import Net

f = Net("03-03", "대표", "10Gbit/s로 어디까지 갈까요?", 0, "꼬임선 Cat6A는 100m, 다중 모드 OM4는 400m, 단일 모드 LR은 10km예요")
f.bars(66, [("꼬임선 (Cat6A)", 100, "100m", "bad"), ("다중 모드 (OM4)", 400, "400m", "shared"), ("단일 모드 (LR)", 10000, "10km", "good")], 10000)
f.done()

f = Net("03-03", "꼬임선", "두 가닥의 차이를 보면 잡음이 지워져요", 0, "가닥 A와 B에 반대 전압을 보내면 잡음은 둘에 똑같이 더해져서 A에서 B를 빼면 사라져요")
B = "10110"; N = lambda u: 7 * math.sin(u * 23) + 5 * math.sin(u * 41 + 1)
def wave(y, sign, noise, t):
    pts = [(170 + k * 2.6, y - sign * (13 if B[min(k // 40, 4)] == "1" else -13) - noise * N(k / 200 * 6)) for k in range(200)]; f.curve(pts, t, 2.2)
for y, n, s, no, t in ((100, "가닥 A", 1, 1, "shared"), (166, "가닥 B", -1, 1, "shared"), (232, "A - B", 1.4, 0, "good")): f.text(24, y + 6, n, 16, t, True); wave(y, s, no, t)
f.done()

f = Net("03-03", "광섬유", "길이 여러 갈래면 빛이 흩어져 도착해요", 0, "다중 모드는 넓은 코어에서 빛이 여러 각도로 튕겨 길이가 달라지고, 단일 모드는 길이 하나라 그대로 도착해요")
for y, h, n, m, t in ((90, 60, "다중 모드", "50µm", "bad"), (196, 14, "단일 모드", "약 9µm", "good")):
    f.text(24, y + h / 2, n, 16, t, True); f.text(24, y + h / 2 + 20, m, 13, "rest"); f.line(150, y, 560, y, "rest", False, 2); f.line(150, y + h, 560, y + h, "rest", False, 2)
f.curve([(150, 120), (560, 120)], "main", 2)
for k, t in ((3, "shared"), (6, "plan")):
    pts = [(150, 120)]; d = 410 / (2 * k)
    for i in range(k): pts += [(150 + d * (2 * i + .5), 93 if i % 1 == 0 else 147), (150 + d * (2 * i + 1.5), 147)]
    f.curve(pts + [(560, 120)], t, 1.6)
f.line(150, 203, 560, 203, "main", False, 2.5)
bump = lambda x, y, w, h: [(x + i * 100 / 40, y - h * math.exp(-((i * 2.5 - 50) / w) ** 2)) for i in range(41)]
f.curve(bump(590, 140, 28, 26), "bad", 2.2); f.curve(bump(590, 214, 8, 44), "good", 2.2)
f.text(640, 82, "도착한 빛", 14, "rest", True, "middle")
f.done()

f = Net("03-03", "여유", "6.2dB 가운데 0.8dB만 남아요", 0, "섬유 4.0, 커넥터 1.0, 이은 곳 0.4를 빼면 여유는 0.8dB예요")
x = 24
for n, v, t in (("섬유 10km", 4.0, "shared"), ("커넥터", 1.0, "main"), ("이음", .4, "rest"), ("여유", .8, "good")):
    w = v * 672 / 6.2; f.box(x, 78, w - 4, 54, "" if v < .5 else n, "" if v < .5 else f"{v}", tone=t, size=16)
    if v < .5: f.text(x + w / 2 - 2, 156, f"{n} {v}", 14, t, True, "middle")
    x += w
f.done()

f = Net("03-03", "도착", "100m를 가는 시간은 거의 같아요", 0, "구리선 약 500ns, 광섬유 약 490ns예요")
f.bars(66, [("구리선", 500, "약 500ns", "shared"), ("광섬유", 490, "약 490ns", "good")], 500)
f.done()

f = Net("03-03", "한쪽", "두 가닥 가운데 하나만 끊기면", 0, "보내는 가닥은 멀쩡하고 받는 가닥만 끊기면 한 방향만 안 돼요")
f.box(24, 74, 120, 96, "서버", tone="main", size=17); f.box(576, 74, 120, 96, "스위치", tone="main", size=17)
f.arrow(146, 98, 574, 98, "잘 가요", tone="good"); f.arrow(574, 146, 380, 146, tone="bad"); f.text(346, 153, "×", 22, "bad", True); f.text(250, 151, "안 와요", 15, "bad", True, "middle")
f.done()
