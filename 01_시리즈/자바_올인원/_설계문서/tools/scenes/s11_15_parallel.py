"""11-15 병렬 스트림 — Spliterator가 반으로 나누고, 공용 ForkJoinPool의 스레드들이 조각을 나눠 처리한 뒤 결과를 합친다"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "병렬 스트림은 어떻게 나눠 일할까", "Spliterator · ForkJoinPool · 결합",
         "list.parallelStream().map(f).sum()이 실행되는 모습이에요. 소스의 Spliterator가 trySplit으로 데이터를 반씩 나눠 조각(잎)을 만들고, "
         "조각마다 하나의 작업이 돼 공용 ForkJoinPool의 스레드와 호출한 스레드가 나눠 처리해요. 각 조각은 순차와 똑같은 Sink 사슬로 처리되고, "
         "조각 결과는 나눈 순서를 거슬러 올라가며 합쳐져요. LinkedList나 Stream.iterate는 반으로 나누지 못하고 앞에서 조금씩 떼어 내서 조각이 고르지 않아요. "
         "공용 풀은 프로그램 전체가 함께 쓰기 때문에, 잠자거나 기다리는 작업을 넣으면 다른 병렬 작업까지 막혀요.",
         scenes=[(3.0, "① parallelStream(): 소스는 그대로, 실행 방식만 '나눠서'로"),
                 (3.4, "② trySplit: 반으로, 또 반으로 — 조각(잎)이 될 때까지"),
                 (3.4, "③ 조각마다 작업 하나 — main과 공용 풀 일꾼이 나눠 맡아요"),
                 (3.2, "④ 조각 안에서는 순차와 똑같이: map → 부분 합"),
                 (3.2, "⑤ 나눈 길을 거슬러 올라가며 결합: 부분 합 + 부분 합"),
                 (3.6, "⑥ 반으로 못 나누는 소스: 앞에서 1024, 2048…개씩 떼어 냄"),
                 (3.6, "⑦ 공용 풀은 모두의 것 — 잠자는 작업이 일꾼을 붙잡아요"),
                 (3.8, "⑧ 병렬이 이기는 조건: 많고·무겁고·잘 나뉘고·독립적일 때")])

N = 16
VALS = [3, 1, 4, 1, 5, 9, 2, 6, 5, 3, 5, 8, 9, 7, 9, 3]
CW = 40
X0 = (W - N * CW) / 2          # 80
ROW = 132


def cells(y, lo, hi, color="blue", dim=False, label=True, h=30):
    line, fill = C[color]
    out = ""
    for i in range(lo, hi):
        x = X0 + i * CW
        out += a.rect(x + 1, y, CW - 2, h, "#F3F1EC" if dim else fill, MUTED if dim else line, rx=5, sw=1.2)
        if label:
            out += a.text(x + CW / 2, y + h / 2 + 5, str(VALS[i]), size=12.5, anchor="middle", mono=True, color=MUTED if dim else TEXT)
    return out


def bracket(lo, hi, y, color="gray", text=None):
    x1, x2 = X0 + lo * CW + 3, X0 + hi * CW - 3
    line = C[color][0] if color != "gray" else MUTED
    out = f'<path d="M {x1} {y} L {x1} {y + 6} L {x2} {y + 6} L {x2} {y}" fill="none" stroke="{line}" stroke-width="1.4"/>'
    if text:
        out += a.text((x1 + x2) / 2, y + 22, text, size=11.5, anchor="middle", color=line, weight="700")
    return out


def strip(code, size=13):
    line, fill = C["yellow"]
    return a.rect(24, 60, 752, 40, fill, line, rx=8, sw=1.4) + a.text(38, 86, code.replace(" ", NB), size=size, mono=True, weight="700")


def note(lines, color="gray", y=430):
    line, fill = C[color]
    out = a.rect(24, y, 752, 66, fill if color != "gray" else "#FFFFFF", line if color != "gray" else "#D6D2C8", rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(42, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    return out


# ── ① 소스 ──────────────────────────────────────────────────────────
a.add(strip("list.parallelStream().map(x -> x * x).sum()"), show=[1])
a.add(cells(ROW, 0, N) + a.text(X0, ROW - 10, "소스 Spliterator 하나 (16개)", size=12, color=SUB, weight="700"), show=[1, 2])
a.add(note(["parallel()은 데이터를 바꾸지 않아요 — 파이프라인에 '병렬로 실행' 표시만 해요", "최종 연산 sum()이 불릴 때 비로소 나누기 시작해요. 순차·병렬은 같은 파이프라인의 실행 방식 차이예요."]), show=[1])

# ── ② 나누기 ────────────────────────────────────────────────────────
a.add(strip("trySplit() → 앞 절반을 새 Spliterator로 떼어 줌 (ArrayList는 인덱스 계산 한 번)", size=12.5), show=[2])
L1, L2 = ROW + 62, ROW + 124
a.add(cells(L1, 0, 8, "green") + cells(L1, 8, 16, "green")
      + a.text(X0 + 4 * CW, L1 - 8, "8", size=11, anchor="middle", color=C["green"][0], weight="700")
      + a.text(X0 + 12 * CW, L1 - 8, "8", size=11, anchor="middle", color=C["green"][0], weight="700"), show=[2])
leaf = ""
for k, (lo, hi) in enumerate([(0, 4), (4, 8), (8, 12), (12, 16)]):
    leaf += cells(L2, lo, hi, "purple")
    leaf += bracket(lo, hi, L2 + 36, "purple", f"조각 {k + 1}")
UP = -110
a.add(leaf, show=[2, 3, 4, 5], pos={2: (0, 0), 3: (0, UP), 4: (0, UP), 5: (0, UP)})
L2S = L2 + UP
a.add(a.path_arrow(f"M {X0 + 8 * CW} {ROW + 34} L {X0 + 8 * CW} {L1 - 2}", color="green", sw=1.4, dash="4 3"), show=[2])
a.add(a.text(X0 + 8 * CW + 8, ROW + 50, "반", size=11, color=C["green"][0], weight="700"), show=[2])
a.add(note(["조각 크기 기준: 전체 ÷ (병렬도 × 4) — 이 컴퓨터(2코어, 병렬도 1)는 4조각", "실습 ②: ArrayList 10만 개 → 50000, 25000, 12500… 정확히 반씩. 너무 잘게 나누면 작업 관리 비용이 커져요."]), show=[2])

# ── ③ 스레드 배정 ───────────────────────────────────────────────────
a.add(strip("조각 = ForkJoinTask — 일꾼은 main(호출한 스레드) + commonPool-worker-1"), show=[3])
LANE_Y = [300, 350]
lanes = ""
for k, (name, col) in enumerate([("main", "blue"), ("worker-1", "orange")]):
    y = LANE_Y[k]
    lanes += a.rect(24, y, 110, 36, C[col][1], C[col][0], rx=8, sw=1.4) + a.text(79, y + 23, name, size=12.5, anchor="middle", mono=True, weight="700", color=C[col][0])
    lanes += a.rect(144, y, 632, 36, "#FFFFFF", "#D6D2C8", rx=8, sw=1.1, dash="4 3")
a.add(lanes, show=[3, 4])
JOBS = [(0, "조각 1", "blue"), (0, "조각 2", "blue"), (1, "조각 3", "orange"), (1, "조각 4", "orange")]
jobs = ""
for k, (lane, t, col) in enumerate(JOBS):
    x = 160 + (k % 2) * 150 + (0 if lane == 0 else 0)
    y = LANE_Y[lane] + 6
    jobs += a.rect(x, y, 130, 24, C[col][1], C[col][0], rx=6, sw=1.2) + a.text(x + 65, y + 17, t, size=12, anchor="middle", weight="700")
a.add(jobs, show=[3, 4])
a.add(a.text(470, LANE_Y[0] + 23, "남는 조각은 deque에 → 쉬는 일꾼이 훔쳐 감(work stealing)", size=11.5, color=SUB), show=[3])
a.add(note(["공용 ForkJoinPool의 일꾼 수 = 코어 수 - 1, 그리고 호출한 스레드도 함께 일해요", "실습 ①: 2코어 → 병렬도 1 → 일한 스레드 [ForkJoinPool.commonPool-worker-1, main]"]), show=[3])

# ── ④ 조각 안 ──────────────────────────────────────────────────────
a.add(strip("조각마다: 순차와 똑같은 Sink 사슬 (map → sum)"), show=[4])
PS = [27, 146, 123, 220]
part = ""
for k in range(4):
    lo = k * 4
    cx = X0 + (lo + 2) * CW
    part += a.rect(cx - 52, L2S + 64, 104, 26, "#FFFFFF", C["purple"][0], rx=13, sw=1.5)
    part += a.text(cx, L2S + 82, f"부분 합 {PS[k]}", size=12, anchor="middle", weight="700", color=C["purple"][0])
a.add(part, show=[4, 5])
a.add(a.text(470, LANE_Y[0] + 23, "각자 자기 조각만 — 공유하는 것 없음", size=11.5, color=SUB), show=[4])
a.add(note(["조각 안은 11-12의 그 파이프라인 그대로: wrapSink → copyInto", "그래서 람다가 바깥 상태를 바꾸면 여러 스레드가 동시에 바꾸게 돼요(실습 ⑥·⑨)."]), show=[4])

# ── ⑤ 결합 ─────────────────────────────────────────────────────────
a.add(strip("결합: 나눈 길을 거슬러 올라가며  27+146=173 · 123+220=343 · 173+343=516"), show=[5])
cb = ""
yA, yB = L2S + 118, L2S + 168
for (lo, hi, v) in [(0, 8, 173), (8, 16, 343)]:
    cx = X0 + (lo + hi) / 2 * CW
    cb += a.rect(cx - 50, yA, 100, 28, C["green"][1], C["green"][0], rx=14, sw=1.5) + a.text(cx, yA + 19, str(v), size=13, anchor="middle", weight="700", mono=True)
    cb += a.path_arrow(f"M {X0 + (lo + 2) * CW} {L2S + 90} L {cx - 10} {yA}", color="green", sw=1.3)
    cb += a.path_arrow(f"M {X0 + (lo + 6) * CW} {L2S + 90} L {cx + 10} {yA}", color="green", sw=1.3)
cx = X0 + 8 * CW
cb += a.rect(cx - 60, yB, 120, 30, C["blue"][1], C["blue"][0], rx=15, sw=1.8) + a.text(cx, yB + 20, "sum = 516", size=13.5, anchor="middle", weight="700", mono=True)
cb += a.path_arrow(f"M {X0 + 4 * CW} {yA + 28} L {cx - 14} {yB}", color="blue", sw=1.4) + a.path_arrow(f"M {X0 + 12 * CW} {yA + 28} L {cx + 14} {yB}", color="blue", sw=1.4)
a.add(cb, show=[5])
a.add(note(["결합이 맞으려면 연산이 결합 법칙을 만족해야 해요(11-11 ④⑤)", "컬렉터는 결합자로 그릇을 합쳐요(11-13 ⑩). toList()는 조각 순서대로 이어 붙여 순서가 지켜져요(실습 ⑥)."], "green"), show=[5])

# ── ⑥ 나쁜 소스 ────────────────────────────────────────────────────
a.add(strip("LinkedList·Stream.iterate.trySplit(): 앞에서 1024개, 2048개, 3072개…를 배열로 복사해 떼어 냄", size=12), show=[6])
GOOD = [50000, 25000, 12500, 6250, 3125]
BAD = [1024, 2048, 3072, 4096, 5120]
bars = a.text(24, 140, "ArrayList 10만 개 (반씩)", size=12.5, weight="700", color=C["green"][0])
xx = 24
for v in GOOD:
    w = v / 100000 * 740
    bars += a.rect(xx, 150, max(w - 2, 6), 30, C["green"][1], C["green"][0], rx=4, sw=1.1)
    if w > 50:
        bars += a.text(xx + w / 2, 170, f"{v:,}", size=11.5, anchor="middle", mono=True)
    xx += w
bars += a.text(24, 222, "LinkedList 10만 개 (앞에서 조금씩)", size=12.5, weight="700", color=C["red"][0])
xx = 24
for v in BAD:
    w = v / 100000 * 740
    bars += a.rect(xx, 232, max(w - 2, 6), 30, C["red"][1], C["red"][0], rx=4, sw=1.1)
    xx += w
bars += a.rect(xx, 232, 764 - xx, 30, "#F3F1EC", "#D6D2C8", rx=4, sw=1.1, dash="4 3")
bars += a.text(xx + (764 - xx) / 2, 252, "남은 84,640개 — 여전히 한 덩어리", size=11.5, anchor="middle", color=C["red"][0], weight="700")
bars += a.text(24, 300, "1024 · 2048 · 3072 · 4096 · 5120 → 조각이 작고 고르지 않음, 노드를 따라가며 배열로 복사까지", size=11.5, color=SUB)
bars += a.text(24, 340, "실습 ⑤ 200만 개 병렬: ArrayList 15~17 · LinkedList 27~40 · iterate 169~261 ms (순차 ArrayList 18~38 ms)", size=12.5, color=TEXT, weight="700")
a.add(bars, show=[6])
a.add(note(["병렬의 성패는 소스가 얼마나 싸고 고르게 나뉘느냐에서 갈려요", "배열·ArrayList·range는 반씩, LinkedList·iterate·Iterator 기반은 조금씩, HashSet은 해시 칸 범위로 나눠요."], "yellow", y=380), show=[6])

# ── ⑦ 공용 풀 ──────────────────────────────────────────────────────
a.add(strip("IntStream.range(0, 8).parallel().forEach(i -> sleep(200))   →  약 800 ms", size=12.5), show=[7])
pool = a.rect(24, 120, 470, 200, "#FFFFFF", "#D6D2C8", rx=10, sw=1.3)
pool += a.text(40, 144, "공용 ForkJoinPool (프로그램 전체가 함께 씀)", size=12.5, weight="700", color=SUB)
for k, (name, col) in enumerate([("main", "blue"), ("worker-1", "orange")]):
    y = 160 + k * 70
    pool += a.rect(40, y, 100, 50, C[col][1], C[col][0], rx=8, sw=1.4) + a.text(90, y + 30, name, size=12.5, anchor="middle", mono=True, weight="700", color=C[col][0])
    for j in range(4):
        x = 152 + j * 82
        pool += a.rect(x, y + 8, 76, 34, "#F3F1EC", C[col][0], rx=6, sw=1.1) + a.text(x + 38, y + 30, "sleep 200", size=11, anchor="middle", mono=True)
pool += a.text(40, 304, "8개 ÷ 스레드 2 = 4바퀴 × 200 ms", size=12, color=TEXT, weight="700")
other = a.rect(510, 120, 266, 200, C["red"][1], C["red"][0], rx=10, sw=1.4)
other += a.text(526, 146, "같은 시각, 다른 요청의", size=12.5, weight="700", color=C["red"][0])
other += a.text(526, 168, "parallelStream()은?", size=12.5, weight="700", color=C["red"][0])
other += a.text(526, 200, "→ 일꾼이 잠들어 있어서", size=12, color=TEXT)
other += a.text(526, 222, "   줄 서서 기다려요", size=12, color=TEXT)
other += a.text(526, 262, "전용 ForkJoinPool(8): 약 204 ms", size=11.5, color=SUB, mono=True)
other += a.text(526, 284, "가상 스레드: 약 212 ms", size=11.5, color=SUB, mono=True)
a.add(pool + other, show=[7])
a.add(note(["병렬 스트림은 CPU 계산용 — 기다리는 일(I/O·sleep·잠금)은 넣지 마세요", "기다리는 일이 많으면 가상 스레드(14-15)나 전용 실행기가 맞아요. 공용 풀을 막으면 서버 전체의 병렬 작업이 느려져요(실습 ⑦)."], "yellow", y=380), show=[7])

# ── ⑧ 조건과 요약 ───────────────────────────────────────────────────
SX9, SY9, SW9, SH9 = 24, 60, 752, 436
sm = a.rect(SX9, SY9, SW9, SH9, C["green"][1], C["green"][0], rx=12, sw=1.5)
sm += a.text(SX9 + SW9 / 2, SY9 + 38, "병렬이 이기는 다섯 조건", size=16, weight="700", anchor="middle")
LINES = [("많고 무겁다: 원소 수 N × 원소당 일 Q가 크다", "1천 개 합은 병렬이 3~5배 느렸고(④), 3천만 개 계산은 약 1.8배 빨랐어요(③, 2코어)"),
         ("잘 나뉜다: 배열·ArrayList·IntStream.range", "LinkedList·Stream.iterate는 조각이 고르지 않아 오히려 느려요(⑤)"),
         ("독립적이다: 바깥 상태를 바꾸지 않는 순수 함수", "공유 리스트에 add하면 20번 중 6~19번 원소를 잃었어요(⑥)"),
         ("결합이 싸다: sum·count·toList, 순서가 꼭 필요 없다", "순서를 버리면(unordered) distinct→limit이 수백 배 빨랐어요(⑧)"),
         ("기다리지 않는다: CPU만 쓰는 일", "sleep·I/O는 공용 풀을 붙잡아 다른 병렬 작업까지 막아요(⑦)")]
for k, (h1, h2) in enumerate(LINES):
    yy = SY9 + 88 + k * 70
    sm += a.rect(SX9 + 36, yy - 18, 30, 30, "#FFFFFF", C["green"][0], rx=15, sw=1.5)
    sm += a.text(SX9 + 51, yy + 2, str(k + 1), size=13, weight="700", anchor="middle", color=C["green"][0])
    sm += a.text(SX9 + 84, yy, h1, size=13.5, weight="700")
    sm += a.text(SX9 + 84, yy + 22, h2, size=12, color=SUB)
a.add(sm, show=[8])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("11-15_parallel.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
