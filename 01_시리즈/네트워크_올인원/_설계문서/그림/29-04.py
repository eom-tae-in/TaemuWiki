"""29-04 큐잉과 사용률. 잰 값은 _examples/29-01의 가게 서버, 셈한 값은 _examples/29-04/Line.java(손님 백만 명). 2026-12-25."""
from netfig import Net

f = Net("29-04", "대표", "자리 10개, 한 번에 평균 10ms인 서버", 0, "자리가 82% 찰 때까지는 거의 그대로이다가, 97%에서 다섯 배가 돼요")
f.bars(80, [("51% 참", 11, "11ms", "good"), ("70% 참", 11, "11ms", "good"), ("82% 참", 13, "13ms", "good"), ("92% 참", 19, "19ms", "shared"), ("97% 참", 57, "57ms", "bad")], most=57, x=110, w=500, h=30, gap=10)
f.done()

f = Net("29-04", "곡선", "기다리는 시간 (일하는 시간의 몇 배)", 0, "자리가 하나면 80%에서 이미 네 배를 기다려요. 자리가 열이면 95%에서 두 배가 안 돼요")
X, Y = (lambda u: 90 + (u - 50) * 11), (lambda v: 330 - v * 12)
for v in (0, 5, 10, 15, 20): f.line(90, Y(v), 640, Y(v), "rest" if v == 0 else "plain", width=1, dashed=v > 0); f.text(78, Y(v) + 5, f"{v}배" if v else "0", 13, "rest", anchor="end")
for u in (50, 60, 70, 80, 90, 100): f.text(X(u), 352, f"{u}%", 13, "rest", anchor="middle")
one = [(50, 1.01), (55, 1.23), (60, 1.51), (65, 1.87), (70, 2.35), (75, 3.03), (80, 4.05), (85, 5.73), (90, 9.14), (92, 11.67), (94, 16.02), (95, 19.61)]
ten = [(50, 0), (70, .07), (80, .21), (90, .68), (95, 1.71), (97, 3.17), (98, 5.14), (99, 10.87)]
for pts, color in ((one, "#D93A3A"), (ten, "#2F8F46")): f.shapes.append('<path d="M' + " L".join(f"{X(u):g} {Y(v):g}" for u, v in pts) + f'" fill="none" stroke="{color}" stroke-width="3" stroke-linejoin="round"/>')
f.text(X(80) - 12, Y(4.05) - 14, "자리 1개", 15, "bad", True, "end"); f.text(X(82), Y(0.3) - 12, "자리 10개", 15, "good", True, "middle")
f.text(X(75), 374, "자리가 찬 비율", 13, "rest", anchor="middle")
f.done()

f = Net("29-04", "모양", "80% 찼을 때 기다린 시간", 0, "평균이 같아도 가끔 아주 긴 일이 섞이면, 그 뒤에 선 모두가 기다려요")
f.bars(80, [("늘 같은 시간", 2.0, "2배", "good"), ("들쭉날쭉", 4.05, "4배", "shared"), ("백에 하나가 50배", 23.1, "23배", "bad")], most=23.1, x=170, w=450, h=34, gap=12)
f.done()

f = Net("29-04", "한_줄", "자리 10개가 90% 찼을 때", 0, "저마다 줄을 서면 옆자리가 비어도 못 가요. 한 줄로 서면 비는 자리로 바로 가요")
for x0, title, tone in ((24, "저마다 줄: 9.1배 기다림", "bad"), (372, "한 줄: 0.7배 기다림", "good")): f.panel(x0, 66, 324, 190, title, tone)
for k, wait in enumerate((3, 0, 1)):
    x = 56 + k * 96; f.box(x, 108, 72, 34, "빔" if k == 1 else "일함", tone="rest" if k == 1 else "main", size=14)
    for j in range(wait): f.box(x + 21, 150 + j * 32, 30, 26, "", tone="bad")
for k in range(3): f.box(404 + k * 96, 108, 72, 34, "일함", tone="main", size=14)
for j in range(1): f.box(404 + 96 + 21, 150 + j * 32, 30, 26, "", tone="good")
f.done()

f = Net("29-04", "병목", "1초에 끝낸 요청", 0, "좁은 곳을 두고 다른 곳을 넓히면 그대로예요. 좁은 곳을 넓히면 다음으로 좁은 곳이 나타나요")
f.bars(80, [("처음", 190, "190개", "rest"), ("자리를 두 배로", 190, "190개", "bad"), ("잠금을 짧게", 390, "390개", "good"), ("그다음 자리를 두 배로", 780, "780개", "good")], most=780, x=200, w=420, h=32, gap=12)
f.done()
