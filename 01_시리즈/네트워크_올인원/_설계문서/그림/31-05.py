"""31-05 Prometheus와 Grafana. 값은 _examples/31-05에서 2026-12-25에 잰 것이에요."""
from netfig import Net

f = Net("31-05", "대표", "빌리기 287건이 든 칸 하나", 250, "실제로는 모두 1.83초 근처였는데, 칸 안에 고르게 퍼졌다고 보고 어림해서 2.12초가 나왔어요")
X, W = 60, 620
px = lambda ms: X + (ms - 1750) / 440 * W
f.shapes.append(f'<rect x="{px(1790):.0f}" y="112" width="{px(2147) - px(1790):.0f}" height="60" rx="8" fill="#e8f0fe" stroke="#1f4fd8" stroke-width="1.5"/>')
f.shapes.append(f'<rect x="{px(1797):.0f}" y="112" width="{px(1839) - px(1797):.0f}" height="60" rx="4" fill="#bfe3c6" stroke="#1b7f3b" stroke-width="1.5"/>')
f.shapes.append(f'<path d="M{px(2117):.0f} 104V180" stroke="#c62828" stroke-width="3" fill="none"/>')
f.text(px(1800), 98, "실제 P95 1,835ms", 16, "good", True, "start")
f.text(px(2150), 98, "그래프의 P95 2,117ms", 16, "bad", True, "end")
f.text(px(1790), 196, "1,790ms", 14, "plain", False, "middle")
f.text(px(2147), 196, "2,147ms", 14, "plain", False, "middle")
f.done()

f = Net("31-05", "섞기", "보기 90%, 빌리기 10%일 때 전체의 P95", 0, "화면마다의 P95를 평균 내면 실제의 절반쯤이에요. 칸을 먼저 더하면 실제에 가까워요")
f.bars(78, [("손님이 잰 값", 42, "42ms", "good"), ("칸을 더한 뒤 셈", 40, "40ms", "main"), ("P95끼리 평균", 23, "23ms", "bad")], most=42, x=170, w=430, h=34, gap=12)
f.done()

N = [(8, 581), (10, 650), (12, 730), (14, 810), (16, 890), (18, 970), (20, 1050), (22, 1130), (28, 8), (30, 86), (32, 166), (34, 246), (36, 326), (38, 406), (40, 486), (42, 566), (44, 646), (46, 726), (48, 806)]
R = [(8, 16.7), (10, 21.5), (12, 26), (14, 38.2), (16, 40), (22, 40), (24, 29.1), (26, 19.1), (28, 1.3), (30, 16.5), (32, 26.6), (34, 36.6), (36, 40), (48, 40)]
f = Net("31-05", "다시_켜기", "부르는 동안 결제 앱을 다시 켜면", 400, "누적된 수는 0부터 다시 시작해요. 늘어난 속도는 음수가 되지 않고 잠깐 내려갔다 돌아와요")
X, W = 150, 530
px = lambda t: X + (t - 8) / 40 * W
def chart(rows, top, h, most, color):
    py = lambda v: top + h - v / most * h
    f.shapes.append(f'<path d="M{X} {top + h}H{X + W}M{X} {top}H{X + W}" stroke="#d9d9d4" fill="none"/>')
    f.text(X - 10, top + 5, f"{most:,}", 13, "rest", False, "end"); f.text(X - 10, top + h + 5, "0", 13, "rest", False, "end")
    seg = [[]]
    for t, v in rows:
        if seg[-1] and most > 100 and t - seg[-1][-1][0] > 3: seg.append([])
        seg[-1].append((t, v))
    for s in seg: f.shapes.append('<path d="M' + "L".join(f"{px(t):.1f} {py(v):.1f}" for t, v in s) + f'" stroke="{color}" stroke-width="3" fill="none" stroke-linejoin="round"/>')
f.text(24, 84, "누적된 수", 15, "shared", True); chart(N, 96, 92, 1200, "#c2570c")
f.text(24, 222, "1초에 늘어난 수", 15, "main", True); chart(R, 234, 72, 40, "#1f4fd8")
f.text(24, 350, "up", 15, "plain", True)
for a, b, s, tone in ((8, 24, "1", "good"), (24, 28, "0", "bad"), (28, 48, "1", "good")): f.box(px(a), 332, px(b) - px(a) - 2, 28, s, tone=tone, size=14)
for t in (8, 28, 48): f.text(px(t), 382, f"{t - 8}초", 13, "plain", False, "middle")
f.done()

T = list(range(0, 69, 4))
P95 = [39, 39, 39, 39, 39, 39, 942, 1737, 2403, 3116, 3473, 3520, 3528, 3528, 3529, 3528, 3524, 3494]
REQ = [24, 24, 28, 34, 40, 40, 39, 38, 37, 36, 36, 36, 41, 42, 43, 44, 45, 45]
BAD = [0, 0, 0, 0, 0, 0, 0, 0, 0, 2.5, 5.2, 7.8, 7.1, 6.8, 6.6, 6.3, 5.1, 2.7]
DBQ = [0, 0, 0, 0, 0, 24, 53, 82, 112, 121, 120, 120, 0, 0, 0, 0, 0, 0]
f = Net("31-05", "화면", "대여 앱의 DB를 0.3초 늦춘 동안 화면의 네 칸", 396, "주황 띠가 DB를 늦춘 동안이에요. 지연, 오류, DB 줄은 함께 오르고 트래픽은 그대로예요")
def small(x, y, name, vals, most, top, tone, color):
    w, h = 300, 88
    f.text(x, y, name, 15, tone, True)
    f.shapes.append(f'<rect x="{x + 18 / 68 * w:.0f}" y="{y + 14}" width="{25 / 68 * w:.0f}" height="{h}" fill="#fde8d7"/>')
    f.shapes.append(f'<path d="M{x} {y + 14 + h}H{x + w}M{x} {y + 14}H{x + w}" stroke="#d9d9d4" fill="none"/>')
    f.shapes.append('<path d="M' + "L".join(f"{x + t / 68 * w:.1f} {y + 14 + h - v / most * h:.1f}" for t, v in zip(T, vals)) + f'" stroke="{color}" stroke-width="3" fill="none" stroke-linejoin="round"/>')
    f.text(x + w, y, top, 13, "rest", False, "end")
small(30, 90, "지연 P95", P95, 4000, "위 끝 4초", "main", "#1f4fd8")
small(380, 90, "트래픽", REQ, 60, "위 끝 1초 60번", "main", "#1f4fd8")
small(30, 238, "오류", BAD, 10, "위 끝 10%", "bad", "#c62828")
small(380, 238, "DB 연결을 기다리는 줄", DBQ, 150, "위 끝 150명", "shared", "#c2570c")
f.text(30, 366, "0초", 13, "plain"); f.text(330, 366, "68초", 13, "plain", False, "end")
f.text(380, 366, "0초", 13, "plain"); f.text(680, 366, "68초", 13, "plain", False, "end")
f.done()

f = Net("31-05", "빈_창", "1분마다 읽을 때, 지금부터 거꾸로 본 창", 0, "창 안에 점이 둘은 있어야 늘어난 속도를 셈해요. 30초 창에는 하나, 4분 창에는 넷이 들어와요")
X, W = 130, 550
px = lambda t: X + t / 270 * W
f.text(24, 100, "읽은 점", 15, "plain", True)
f.shapes.append(f'<path d="M{X} 95H{X + W}" stroke="#d9d9d4" fill="none"/>')
for t in (20, 80, 140, 200, 260): f.shapes.append(f'<circle cx="{px(t):.0f}" cy="95" r="7" fill="#1f4fd8"/>')
f.text(24, 146, "30초 창", 15, "bad", True); f.box(px(240), 126, px(270) - px(240), 32, "1개", tone="bad", size=14); f.text(px(236), 147, "셈할 수 없음", 14, "bad", False, "end")
f.text(24, 196, "4분 창", 15, "good", True); f.box(px(30), 176, px(270) - px(30), 32, "4개, 늘어난 속도가 나옴", tone="good", size=14)
f.done()
