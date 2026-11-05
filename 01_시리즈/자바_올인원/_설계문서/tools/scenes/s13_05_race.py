"""13-05 경쟁 조건과 임계 영역 — count++ 세 단계가 끼어들어 증가 하나가 사라지는 과정과, 락으로 막는 과정"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "증가 하나가 사라지는 순간", "count++ = 읽기 → 더하기 → 쓰기",
         "count++ 한 줄은 바이트코드로 getfield(읽기), iconst_1과 iadd(더하기), putfield(쓰기) 세 단계예요. "
         "스레드 A가 5를 읽은 뒤 운영체제가 A를 내리고 B를 올리면, B도 5를 읽어 6을 써요. 돌아온 A는 스택에 남은 5에 1을 더해 다시 6을 써요. "
         "두 번 증가했는데 1만 늘어난 갱신 손실이에요. 세 단계를 락으로 묶은 임계 영역으로 만들면 B는 A가 끝날 때까지 BLOCKED로 기다리고, "
         "A가 놓은 뒤 6을 읽어 7을 써요. 실측에서 스레드 4개가 volatile int에 100만 번씩 더하자 180만~283만이 나왔고, synchronized·AtomicInteger·LongAdder는 정확히 400만이었어요.",
         scenes=[(3.6, "① count++ 한 줄은 바이트코드 세 단계: 읽기 → 더하기 → 쓰기"),
                 (3.6, "② 스레드 A가 읽어요: 힙의 5를 A의 스택으로"),
                 (3.8, "③ 운영체제가 A를 내리고 B를 올려요 — B도 5를 읽어요"),
                 (3.8, "④ B: 5 + 1 = 6, count에 6을 써요"),
                 (4.4, "⑤ A가 돌아와 이어서 해요: 스택엔 아직 5 → 6을 써요. 증가 하나가 사라졌어요"),
                 (4.0, "⑥ 세 단계를 락으로 묶으면(임계 영역): A가 쥔 동안 B는 입구에서 BLOCKED"),
                 (4.0, "⑦ A가 락을 놓자 B가 들어와 6을 읽고 7을 써요 — 두 번 증가 = +2"),
                 (4.8, "⑧ 실측: 스레드 4개 × 100만 번")])

MAIN = list(range(1, 8))


def strip(code, show, size=12.4):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


# ── 패널 ───────────────────────────────────────────────────────────────
TX = {"A": 24, "B": 536}
for t, x in TX.items():
    a.add(a.panel(x, 104, 240, 290, f"스레드 {t} — 개인 작업대(스택)", label_color=C["blue"][0]), show=MAIN)
a.add(a.panel(284, 104, 232, 290, "힙 — 모두가 함께 쓰는 창고", label_color=C["orange"][0]), show=MAIN)

STEPS = [("getfield count", "읽기"), ("iconst_1 · iadd", "더하기"), ("putfield count", "쓰기")]
SY = [134, 176, 218]
for t, x in TX.items():
    for k, (code, what) in enumerate(STEPS):
        a.add(a.rect(x + 14, SY[k], 212, 32, "#FFFFFF", "#D6D2C8", rx=7, sw=1.2)
              + a.text(x + 26, SY[k] + 21, code, size=11.5, mono=True, color=TEXT)
              + a.text(x + 214, SY[k] + 21, what, size=11, anchor="end", color=MUTED, weight="700"), show=MAIN)
    a.add(a.text(x + 14, 286, "피연산자 스택", size=11.5, color=MUTED, weight="700"), show=MAIN)

# 현재 단계 강조 (스레드별, 장면별 위치)
def step_marker(t, steps_by_scene, color="yellow"):
    x = TX[t]
    shown = sorted(steps_by_scene)
    pos = {sc: (0, SY[st] - SY[0]) for sc, st in steps_by_scene.items()}
    a.add(a.rect(x + 11, SY[0] - 3, 218, 38, "none", C[color][0], rx=9, sw=3), show=shown, pos=pos)

step_marker("A", {2: 0, 5: 2, 6: 2})
step_marker("B", {3: 0, 4: 2, 7: 2})


def stack_val(t, val, show, color="blue"):
    x = TX[t]
    line, fill = C[color]
    a.add(a.rect(x + 14, 296, 212, 44, fill, line, rx=8, sw=1.5) + a.text(x + 120, 325, val, size=17, anchor="middle", mono=True, weight="700"), show=show)

stack_val("A", "5", [2, 3, 4])
stack_val("A", "5 + 1 = 6", [5], color="red")
stack_val("A", "5 + 1 = 6", [6], color="green")
stack_val("B", "5", [3])
stack_val("B", "5 + 1 = 6", [4])
stack_val("B", "6 + 1 = 7", [7], color="green")


def status(t, s, color, show):
    x = TX[t]
    line, fill = C[color]
    a.add(a.rect(x + 14, 352, 212, 30, fill, line, rx=15, sw=1.3) + a.text(x + 120, 372, s, size=12, anchor="middle", weight="700", color=line), show=show)

status("A", "코어에서 내려옴 — 5를 쥔 채 멈춤", "gray", [3, 4])
status("A", "RUNNABLE — 이어서 실행", "green", [2, 5])
status("B", "아직 차례 안 옴", "gray", [2])
status("B", "RUNNABLE", "green", [3, 4])
status("A", "🔒 락을 쥐고 세 단계", "green", [6])
status("B", "BLOCKED — 입구에서 대기", "red", [6])
status("A", "락을 놓고 끝", "gray", [7])
status("B", "🔒 락을 쥐고 세 단계", "green", [7])

# 힙의 count
def count_box(val, color, show, sub=None):
    line, fill = C[color]
    out = a.rect(310, 168, 180, 74, fill, line, rx=10, sw=2) + a.text(400, 213, f"count = {val}", size=19, anchor="middle", mono=True, weight="700")
    if sub:
        out += a.text(400, 268, sub, size=12, anchor="middle", color=line, weight="700")
    a.add(out, show=show)

count_box(5, "orange", [1, 2, 3])
count_box(6, "orange", [4])
count_box(6, "red", [5], sub="두 번 증가했는데 +1")
count_box(6, "orange", [6])
count_box(7, "green", [7], sub="두 번 증가 → +2")

# 락 표시
a.add(a.rect(330, 300, 140, 34, C["yellow"][1], C["yellow"][0], rx=8, sw=1.4) + a.text(400, 322, "🔒 LOCK: A", size=12.5, anchor="middle", weight="700"), show=[6])
a.add(a.rect(330, 300, 140, 34, C["yellow"][1], C["yellow"][0], rx=8, sw=1.4) + a.text(400, 322, "🔒 LOCK: B", size=12.5, anchor="middle", weight="700"), show=[7])

# 읽기·쓰기 화살표
a.add(a.arrow(308, 205, 242, 312, "orange", sw=2.2), show=[2])
a.add(a.arrow(492, 205, 558, 312, "orange", sw=2.2), show=[3])
a.add(a.arrow(558, 318, 492, 220, "red", sw=2.2), show=[4])
a.add(a.arrow(242, 318, 308, 220, "red", sw=2.2), show=[5])
a.add(a.arrow(242, 318, 308, 220, "green", sw=2.2), show=[6])
a.add(a.arrow(558, 318, 492, 220, "green", sw=2.2), show=[7])

# ── 띠와 해설 ──────────────────────────────────────────────────────────
strip("count++;   →   getfield count · iconst_1 · iadd · putfield count", [1])
note(["자바 코드 한 줄이 기계에서 한 번에 실행된다는 보장은 없어요",
      "count++는 \"힙에서 읽어 내 스택에 올리기 → 1 더하기 → 힙에 다시 쓰기\" 세 단계 (javap 실측)",
      "운영체제는 이 단계 사이 어디서든 스레드를 코어에서 내릴 수 있어요"], [1])
strip("// 스레드 A: getfield count   → A의 스택 = 5", [2])
note(["A는 힙의 count(5)를 자기 작업대로 가져왔어요 — 이제 A가 아는 값은 \"5\"",
      "이 값은 A의 사본이에요. 힙의 count가 나중에 바뀌어도 A의 스택은 모르는 채 5예요"], [2], color="blue")
strip("// 스레드 B: getfield count   → B의 스택 = 5   (A는 아직 쓰기 전)", [3])
note(["시간 조각이 끝나거나 다른 스레드가 깨어나면, A는 5를 쥔 채 코어에서 내려와요",
      "B가 count를 읽으면 아직 5 — A의 증가는 힙에 쓰이지 않았으니까요",
      "코어가 둘이면 내려오지 않아도 A와 B가 정말 같은 순간에 읽을 수 있어요"], [3], color="blue")
strip("// 스레드 B: iconst_1 · iadd · putfield   → count = 6", [4])
note(["B는 세 단계를 다 마치고 힙에 6을 썼어요",
      "여기까지는 아무 문제가 없어 보여요"], [4])
strip("// 스레드 A: iconst_1 · iadd · putfield   → count = 6  (B의 6을 덮어씀)", [5])
note(["돌아온 A는 하던 일을 이어서 해요: 자기 스택의 5 + 1 = 6을 힙에 써요",
      "B가 쓴 6을 같은 6으로 덮어써서, 두 번 증가했는데 count는 1만 늘었어요 — 갱신 손실(lost update)",
      "예외도 경고도 없어요. 숫자만 조용히 틀려요"], [5], color="red")
strip("synchronized (lock) { count++; }   // 세 단계를 한 덩어리로", [6])
note(["임계 영역: 공유 상태를 읽고 쓰는 구간을 한 번에 한 스레드만 실행하게 막아요",
      "A가 락을 쥔 동안 B는 synchronized 입구에서 BLOCKED (13-03)",
      "세 단계가 다른 스레드에게는 \"한 번에\" 일어난 것처럼 보여요 — 원자성"], [6], color="green")
strip("// B: 락을 얻고 getfield → 6, iadd → 7, putfield → count = 7", [7])
note(["A가 쓰고 락을 놓은 뒤에야 B가 읽으니 B는 6을 봐요",
      "락은 끼어들기(원자성)뿐 아니라 A가 쓴 값이 B에게 보이는 것(가시성)도 보장해요(13-09)",
      "대가: B가 기다린 시간만큼 느려져요 — 임계 영역은 짧을수록 좋아요"], [7], color="green")

# ⑧ 실측
chart = a.panel(24, 104, 752, 290)
chart += a.text(44, 134, "카운터", size=12, weight="700", color=MUTED)
chart += a.text(250, 134, "결과 (3번 실행, 기대값 4,000,000)", size=12, weight="700", color=MUTED)
chart += a.text(625, 134, "시간", size=12, weight="700", color=MUTED)
rows = [("int count++", "gray", [3_883_574, 4_000_000, 4_000_000], "0~31 ms", "운에 따라"),
        ("volatile int count++", "red", [2_834_841, 1_802_428, 1_869_395], "95~99 ms", "늘 틀림"),
        ("synchronized 블록", "green", [4_000_000] * 3, "56~199 ms", ""),
        ("AtomicInteger", "green", [4_000_000] * 3, "74~85 ms", ""),
        ("LongAdder", "green", [4_000_000] * 3, "25~48 ms", "")]
for k, (name, color, vals, ms, tagtxt) in enumerate(rows):
    y = 158 + k * 46
    line, fill = C[color]
    chart += a.text(44, y + 18, name, size=12.5, weight="700", mono=name.startswith(("int", "volatile")))
    for j, v in enumerate(vals):
        w = v / 4_000_000 * 270
        chart += a.rect(250, y + j * 9, w, 7, fill, line, rx=2, sw=1)
    chart += a.text(530, y + 18, f"{min(vals) / 1e6:.2f}~{max(vals) / 1e6:.2f}M" if min(vals) != max(vals) else "4.00M", size=12, mono=True, weight="700", color=line if color == "red" else TEXT)
    chart += a.text(625, y + 18, ms, size=12, mono=True)
    if tagtxt:
        chart += a.text(740, y + 18, tagtxt, size=11.5, anchor="end", color=line, weight="700")
a.add(chart, show=[8])
strip("정리 — 공유 상태의 읽기-수정-쓰기는 한 덩어리(임계 영역)로", [8])
note(["volatile은 가시성만 줘요 — 세 단계는 여전히 끼어들어 절반 가까이 잃었어요",
      "int는 JIT 최적화 때문에 맞을 때도 있어요 — 맞게 나왔다고 맞는 코드가 아니에요",
      "synchronized(락) · AtomicInteger(CAS) · LongAdder(셀 나누기) 셋 다 정확해요 (14장)"], [8], color="yellow")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "13-05_race.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
