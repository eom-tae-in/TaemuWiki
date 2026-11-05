"""16-03 GC 기본 알고리즘 — 표시 → 쓸기 → 압축, 복사, 참조 카운팅, 실측, 비교"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "쓰레기를 치우는 네 가지 방법", "Mark-Sweep · Mark-Compact · Copying · Reference Counting",
         "추적 GC는 먼저 루트에서 닿는 객체에 표시해요. 마크-스윕은 표시 안 된 칸을 빈 칸 목록에 올려서 빠르지만 빈 칸이 조각나요. 실습에서 빈 칸이 3,468칸이나 있어도 가장 큰 조각이 215칸이라 216칸 객체를 못 넣었어요. "
         "마크-컴팩트는 살아 있는 것을 한쪽으로 밀어 붙여 빈 칸을 한 덩어리로 만들지만 힙을 여러 번 훑어요. HotSpot Serial의 전체 GC가 표시, 새 주소 계산, 참조 고치기, 옮기기 네 단계예요. "
         "복사는 살아 있는 것만 다른 공간으로 옮기고 원래 공간을 통째로 비워서 일이 살아 있는 양에만 비례하지만 공간이 더 필요해요. 젊은 GC가 이 방식이라 살아 있는 0 MiB면 0.41 ms, 80 MiB면 41.9 ms였어요. "
         "참조 카운팅은 0이 되는 즉시 치우지만 서로 가리키는 순환은 못 치워요. 파이썬은 그래서 순환 수거기를 따로 둬요.",
         scenes=[(4.4, "① 힙 한 줄과 GC 루트"),
                 (4.2, "② 표시: 루트에서 닿는 것에 ✓"),
                 (4.8, "③ 쓸기: 빈 칸 목록 — 조각난다"),
                 (5.0, "④ 압축: 밀어 붙여 한 덩어리로"),
                 (5.0, "⑤ 복사: 살아 있는 것만 옮기고 통째로 비움"),
                 (5.0, "⑥ 참조 카운팅: 0이면 즉시 — 순환은 못 치움"),
                 (4.8, "⑦ 실측: 일의 양 = 살아 있는 양"),
                 (5.2, "⑧ 네 방법 비교와 자바의 선택")])

ALL = list(range(1, 9))


def strip(code, show, size=12.4):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def mono(x, y, s, size=11, color=TEXT, weight=None, anchor="start"):
    return a.text(x, y, s.replace(" ", NB), size=size, mono=True, color=color, weight=weight, anchor=anchor)


a.add(a.panel(24, 104, 752, 290), show=ALL)

X0, CW = 60, 20
OBJS = [("A", 3, True), ("B", 2, False), ("C", 4, True), ("D", 3, False), ("E", 2, False), ("F", 3, True),
        ("G", 4, False), ("H", 2, True), ("I", 3, False), ("J", 2, True), ("K", 3, False), ("L", 3, True)]
START = {}
c = 0
for n, s, _ in OBJS:
    START[n] = c
    c += s
SIZE = {n: s for n, s, _ in OBJS}
LIVE = {n: l for n, _, l in OBJS}


def cell_x(cell):
    return X0 + cell * CW


def obj(n, x, y, h, style, label=None, size=12.5):
    w = SIZE[n] * CW
    if style == "plain":
        return a.rect(x + 1, y, w - 2, h, "#FFFFFF", C["orange"][0], rx=5, sw=1.4) + a.text(x + w / 2, y + h / 2 + 5, label or n, size=size, anchor="middle", weight="700", color=C["orange"][0])
    if style == "live":
        return a.rect(x + 1, y, w - 2, h, C["green"][1], C["green"][0], rx=5, sw=2) + a.text(x + w / 2, y + h / 2 + 5, label or (n + "✓"), size=size, anchor="middle", weight="700", color=C["green"][0])
    if style == "dead":
        return a.rect(x + 1, y, w - 2, h, "#FFFFFF", C["gray"][0], rx=5, sw=1.2) + a.text(x + w / 2, y + h / 2 + 5, label or n, size=size, anchor="middle", color=MUTED)
    if style == "free":
        return a.rect(x + 1, y, w - 2, h, C["gray"][1], C["gray"][0], rx=5, sw=1.2, dash="4 3") + a.text(x + w / 2, y + h / 2 + 5, label or "빈", size=size - 1.5, anchor="middle", color=MUTED)
    if style == "red":
        return a.rect(x + 1, y, w - 2, h, C["red"][1], C["red"][0], rx=5, sw=2, dash="5 3") + a.text(x + w / 2, y + h / 2 + 5, label or n, size=size, anchor="middle", weight="700", color=C["red"][0])


def ruler(y, show, upto=34):
    out = ""
    for k in range(0, upto + 1, 5 if upto > 20 else 1):
        out += a.text(cell_x(k), y, str(k), size=9.5, anchor="middle", color=MUTED)
    a.add(out, show=show)


ROW_Y = 214
# ── ①~③ 루트와 한 줄 힙 ───────────────────────────────────────────
ROOTS = [("지역 변수 a", "A"), ("static S", "F"), ("스레드 t", "J")]
for nm, tgt in ROOTS:
    x = cell_x(START[tgt]) + SIZE[tgt] * CW / 2
    line, fill = C["blue"]
    a.add(a.rect(x - 52, 118, 104, 28, fill, line, rx=6, sw=1.3) + a.text(x, 137, nm, size=11, anchor="middle", weight="700", color=line)
          + a.arrow(x, 146, x, ROW_Y - 3, "blue", sw=1.7), show=[1, 2])


def arc(s, t, color, show, dy=36, under=False):
    x1 = cell_x(START[s]) + SIZE[s] * CW * 0.62
    x2 = cell_x(START[t]) + SIZE[t] * CW * 0.38
    if under:
        y = ROW_Y + 44
        d = f"M {x1:.0f} {y + 1} Q {(x1 + x2) / 2:.0f} {y + dy} {x2:.0f} {y + 3}"
    else:
        y = ROW_Y
        d = f"M {x1:.0f} {y - 1} Q {(x1 + x2) / 2:.0f} {y - dy} {x2:.0f} {y - 3}"
    a.add(a.path_arrow(d, color, sw=1.5), show=show)


for s, t in [("A", "C"), ("F", "H"), ("J", "L")]:
    arc(s, t, "gray", [1, 2])
for s, t, dy in [("D", "E", 30), ("G", "I", 34), ("I", "G", 34)]:
    arc(s, t, "gray", [1, 2], dy=dy, under=True)

for n, s, l in OBJS:
    x = cell_x(START[n])
    a.add(obj(n, x, ROW_Y, 44, "plain"), show=[1])
    a.add(obj(n, x, ROW_Y, 44, "live" if l else "dead"), show=[2])
    a.add(obj(n, x, ROW_Y, 44, "live" if l else "free"), show=[3])
ruler(ROW_Y + 104, [1, 2])
a.add(a.text(cell_x(34) + 4, ROW_Y + 104, "칸", size=9.5, color=MUTED), show=[1, 2])
a.add(a.text(cell_x(21), ROW_Y + 80, "G ⇄ I 순환", size=10.5, anchor="middle", color=MUTED) + a.text(cell_x(12), ROW_Y + 80, "D → E", size=10.5, anchor="middle", color=MUTED), show=[1, 2])

strip("힙 = 객체가 놓인 한 줄의 칸 · 루트에서 참조가 들어옴", [1])
note(["그림의 힙은 34칸이고 객체 12개가 빈틈없이 놓여 있어요. 칸 수가 곧 객체 크기예요.",
      "루트(지역 변수·static·스레드)가 A·F·J를 가리키고, A→C, F→H, J→L로 이어져요.",
      "B·D·E·G·I·K는 어떤 루트에서도 닿지 않아요. 그중 G와 I는 서로를 가리켜요."], [1])
strip("1단계 표시(mark): 루트에서 참조를 따라 닿는 객체에 ✓", [2])
note(["추적(tracing) GC의 공통 첫 단계예요. 16-02에서 본 그 과정이에요.",
      "표시한 것은 A·C·F·H·J·L 6개, 17칸이에요. 쓰레기 6개는 한 번도 들여다보지 않았어요.",
      "이제 '표시 안 된 칸을 어떻게 다시 쓰게 하느냐'에서 방법이 갈려요."], [2])

# 쓸기: 빈 칸 목록과 큰 객체
holes = [("B",), ("D", "E"), ("G",), ("I",), ("K",)]
fl_y = ROW_Y + 64
prev = (40, fl_y)
a.add(a.text(40, fl_y - 4, "빈 칸 목록", size=10.5, weight="700", color=MUTED), show=[3])
for hset in holes:
    st = START[hset[0]]
    ln = sum(SIZE[h] for h in hset)
    cx = cell_x(st) + ln * CW / 2
    a.add(a.text(cx, ROW_Y + 60, f"{ln}칸", size=10.5, anchor="middle", weight="700", color=C["gray"][0]), show=[3])
a.add(a.text(cell_x(START["D"]) + 50, ROW_Y + 22, "", size=10), show=[3])
a.add(a.rect(cell_x(9) + 1, ROW_Y, 5 * CW - 2, 44, C["gray"][1], C["gray"][0], rx=5, sw=1.2, dash="4 3") + a.text(cell_x(9) + 50, ROW_Y + 27, "빈 (D+E)", size=11, anchor="middle", color=MUTED), show=[3])
a.add(a.rect(cell_x(14) - 60, 128, 6 * CW, 34, C["red"][1], C["red"][0], rx=5, sw=1.8) + a.text(cell_x(14) - 60 + 60, 150, "새 객체 6칸", size=11.5, anchor="middle", weight="700", color=C["red"][0])
      + a.text(cell_x(14) + 74, 150, "✕ 빈 칸 합계 17칸인데 가장 큰 구멍이 5칸", size=11.5, weight="700", color=C["red"][0]), show=[3])
a.add(a.text(60, ROW_Y + 96, "실습(4,096칸 힙): 빈 칸 3,468칸이 98조각 · 가장 큰 조각 215칸 → 216칸 객체를 못 넣음", size=11.2, weight="700", color=TEXT), show=[3])
strip("2단계 쓸기(sweep): 표시 안 된 칸을 '빈 칸 목록'에 올림", [3])
note(["힙을 처음부터 끝까지 훑으며 쓰레기 칸을 목록에 올려요. 객체를 옮기지 않으니 빠르고, 루트의 주소도 그대로예요.",
      "대가는 단편화(fragmentation)예요. 빈 칸이 사이사이 흩어져 '합은 충분한데 한 번에 들어갈 자리가 없는' 상태가 돼요.",
      "할당도 느려져요. 포인터만 밀면 되는 대신(15-15) 목록에서 맞는 구멍을 찾아야 해요."], [3], "red")

# ── ④ 압축 ────────────────────────────────────────────────────────
BY = 140
a.add(a.text(40, BY - 8, "쓸기 뒤", size=10.5, weight="700", color=MUTED), show=[4])
for n, s, l in OBJS:
    x = cell_x(START[n])
    a.add(obj(n, x, BY, 32, "live" if l else "free", label=n if l else " ", size=11.5), show=[4])
AY = 236
a.add(a.text(40, AY - 8, "압축 뒤", size=10.5, weight="700", color=MUTED), show=[4])
dest = 0
for n, s, l in OBJS:
    if not l:
        continue
    x_old = cell_x(START[n]) + s * CW / 2
    x_new = cell_x(dest) + s * CW / 2
    a.add(a.arrow(x_old, BY + 34, x_new, AY - 3, "green", sw=1.3, dash="4 3"), show=[4])
    a.add(obj(n, cell_x(dest), AY, 40, "live", label=n), show=[4])
    dest += s
a.add(a.rect(cell_x(dest) + 1, AY, (34 - dest) * CW - 2, 40, C["gray"][1], C["gray"][0], rx=5, sw=1.2, dash="4 3")
      + a.text(cell_x(dest) + 50, AY + 25, "빈 칸 17칸 한 덩어리", size=11.5, color=MUTED), show=[4])
a.add(a.rect(cell_x(dest) + 190, AY + 4, 6 * CW, 32, C["green"][1], C["green"][0], rx=5, sw=1.8) + a.text(cell_x(dest) + 250, AY + 25, "새 6칸 ✓", size=11.5, anchor="middle", weight="700", color=C["green"][0]), show=[4])
PH = ["① 표시", "② 새 주소 계산 (훑기 1)", "③ 참조 고치기 (훑기 2)", "④ 옮기기 (훑기 3)"]
for k, p in enumerate(PH):
    x = 60 + k * 172
    a.add(a.rect(x, 304, 162, 30, C["purple"][1], C["purple"][0], rx=6, sw=1.2) + a.text(x + 81, 324, p, size=11, anchor="middle", weight="700", color=C["purple"][0]), show=[4])
a.add(a.text(60, 360, "HotSpot Serial 전체 GC 로그(실측): Phase 1 Mark 1.5 ms · 2 Compute new addresses 1.7 · 3 Adjust pointers 2.4 · 4 Move 7.4", size=10.6, color=SUB)
      + a.text(60, 380, "실습: 객체 914개 힙을 세 번 훑음(작업 2,742) — 마크-스윕의 쓸기(914)보다 일이 많아요", size=10.6, color=SUB), show=[4])
strip("2단계 압축(compact): 살아 있는 것을 한쪽으로 밀어 붙임", [4])
note(["빈 칸이 끝에 한 덩어리로 모여서 단편화가 없어요. 할당은 다시 '포인터 밀기'가 돼요(15-15).",
      "대가는 일의 양이에요. 옮길 주소를 정하고, 모든 참조를 새 주소로 고치고, 실제로 옮기느라 힙을 여러 번 훑어요.",
      "객체가 움직이니 그동안 프로그램을 멈춰야 해요(또는 ZGC처럼 장벽으로 감싸야 해요, 16-09)."], [4], "purple")

# ── ⑤ 복사 ────────────────────────────────────────────────────────
FY, TY = 150, 262
a.add(a.text(40, FY - 10, "From 공간 (지금 쓰는 절반)", size=10.8, weight="700", color=MUTED), show=[5])
for n, s, l in OBJS:
    x = cell_x(START[n])
    a.add(obj(n, x, FY, 36, "live" if l else "dead", size=11.5), show=[5])
ORDER = ["A", "F", "J", "C", "H", "L"]
d = 0
for n in ORDER:
    x_old = cell_x(START[n]) + SIZE[n] * CW / 2
    a.add(a.arrow(x_old, FY + 38, cell_x(d) + SIZE[n] * CW / 2, TY - 3, "green", sw=1.3, dash="4 3"), show=[5])
    a.add(obj(n, cell_x(d), TY, 36, "live", label=n), show=[5])
    d += SIZE[n]
a.add(a.rect(cell_x(d) + 1, TY, (34 - d) * CW - 2, 36, C["gray"][1], C["gray"][0], rx=5, sw=1.2, dash="4 3") + a.text(cell_x(d) + 10, TY + 23, "← To 공간(비워 둔 절반): 너비 우선 순서로 채움 · 나머지는 한 덩어리", size=10.6, color=MUTED), show=[5])
a.add(a.text(cell_x(0), TY + 56, "▲ scan: 복사된 객체를 차례로 훑으며 그 자식을 이어서 복사", size=10.5, color=SUB)
      + a.text(cell_x(d), TY + 74, "▲ free: 다음 복사 위치", size=10.5, color=SUB, anchor="middle"), show=[5])
a.add(a.text(cell_x(0), 378, "끝나면 From 전체가 쓰레기 — 하나하나 보지 않고 통째로 '비었음' 처리, 두 공간의 역할을 바꿈", size=11, weight="700", color=C["green"][0]), show=[5])
strip("복사(copying): 살아 있는 것만 빈 공간으로 옮기고 원래 공간을 통째로 비움", [5])
note(["일의 양이 '살아 있는 양'에만 비례해요. 실습에서 죽은 객체 773개는 아예 보지 않았어요(작업 765 vs 압축 2,742+).",
      "표시와 옮기기가 한 번에 끝나고, 결과는 단편화 없이 한 덩어리예요. 따로 쓸기 단계도 없어요.",
      "대가는 공간이에요. 늘 절반을 비워 둬야 해요. 그래서 '대부분 죽는' 젊은 세대에 써요(16-04의 Survivor)."], [5], "green")

# ── ⑥ 참조 카운팅 ─────────────────────────────────────────────────
RC = {"A": 1, "B": 0, "C": 1, "D": 0, "E": 1, "F": 1, "G": 1, "H": 1, "I": 1, "J": 1, "K": 0, "L": 1}
RY = 182
a.add(a.text(40, 132, "각 객체 위의 숫자 = 나를 가리키는 참조 수", size=11, weight="700", color=MUTED), show=[6])
for n, s, l in OBJS:
    x = cell_x(START[n])
    w = s * CW
    style = "live" if l else ("free" if n in "BDEK" else "red")
    lab = n if l else (" " if n in "BDEK" else n)
    a.add(obj(n, x, RY, 40, style, label=lab, size=12), show=[6])
    cnt = RC[n] if n != "E" else 0
    col = C["green"][0] if l else (C["red"][0] if n in "GI" else C["gray"][0])
    a.add(a.rect(x + w / 2 - 12, RY - 30, 24, 22, "#FFFFFF", col, rx=11, sw=1.4) + a.text(x + w / 2, RY - 14, str(cnt), size=11.5, anchor="middle", weight="700", color=col), show=[6])
for s, t, dy in [("G", "I", 30), ("I", "G", 30)]:
    arc_y = RY + 40
    x1 = cell_x(START[s]) + SIZE[s] * CW * 0.62
    x2 = cell_x(START[t]) + SIZE[t] * CW * 0.38
    a.add(a.path_arrow(f"M {x1:.0f} {arc_y + 1} Q {(x1 + x2) / 2:.0f} {arc_y + dy} {x2:.0f} {arc_y + 3}", "red", sw=1.5), show=[6])
a.add(a.text(cell_x(START["G"]) + 70, RY + 84, "G ⇄ I: 서로 1씩 — 영원히 0이 안 됨", size=11, anchor="middle", weight="700", color=C["red"][0]), show=[6])
a.add(a.text(60, 300, "B·D·K: 0 → 즉시 해제 → D가 가리키던 E도 0 → 연쇄 해제 (빈 칸)", size=11, color=SUB)
      + a.text(60, 322, "실습(914개): 바로 해제 396 · 연쇄까지 652 · 순환에 갇혀 못 치운 쓰레기 121개", size=11, color=SUB)
      + a.text(60, 344, "파이썬: 순환 1,000쌍을 버려도 2,000개가 남음 → gc.collect()가 2,000개 수거", size=11, color=SUB)
      + a.text(60, 370, "자바는 참조 카운팅을 안 써요 — 순환이 그냥 치워져요(16-02 실측)", size=11.2, weight="700", color=C["green"][0]), show=[6])
strip("참조 카운팅: 가리키는 수가 0이 되는 순간 해제", [6])
note(["참조를 대입할 때마다 이전 대상은 -1, 새 대상은 +1 해요. 0이 되면 곧바로 치워서 '멈춤'이 없어 보이고 예측 가능해요.",
      "약점 ① 순환은 못 치움 ② 모든 대입에 카운트 증감 비용, 스레드가 여럿이면 원자 연산 ③ 큰 구조가 한꺼번에 0이 되면 연쇄 해제로 멈춤.",
      "파이썬(CPython)·Swift·C++ shared_ptr가 이 방식이에요. 파이썬은 순환용 추적 수거기를 따로 둬요."], [6], "red")

# ── ⑦ 실측 ────────────────────────────────────────────────────────
a.add(a.text(52, 130, "HotSpot Serial · 힙 768 MiB 고정 · 젊은 세대 384 MiB (실측, ① 실습 ⑦)", size=11.8, weight="700", color=TEXT), show=[7])
BARS = [("젊은 GC(복사) · 살아 있는 0 MiB", 0.41, "green"), ("· 20 MiB", 10.01, "green"), ("· 80 MiB", 41.90, "green"),
        ("전체 GC(압축) · 살아 있는 0 MiB", 1.12, "purple"), ("· 40 MiB", 5.15, "purple"), ("· 160 MiB", 16.96, "purple")]
for k, (nm, ms, col) in enumerate(BARS):
    y = 146 + k * 36 + (14 if k >= 3 else 0)
    line, fill = C[col]
    w = max(ms / 41.9 * 330, 3)
    a.add(a.text(268, y + 20, nm, size=11.2, anchor="end", weight="700" if k in (0, 3) else None, color=TEXT) + a.rect(280, y + 4, w, 24, fill, line, rx=4, sw=1.2)
          + a.text(288 + w, y + 21, f"{ms:.2f} ms", size=11.3, weight="700", color=line), show=[7])
a.add(a.text(52, 382, "젊은 세대 384 MiB가 쓰레기로 꽉 차도, 살아 있는 게 없으면 0.41 ms — 쓰레기 양은 상관없어요", size=11, weight="700", color=C["green"][0]), show=[7])
strip("추적 GC의 일 = 살아 있는 양 (쓰레기가 아니라)", [7])
note(["복사는 살아 있는 1 MiB에 약 0.5 ms가 들었어요. 20 → 80 MiB로 4배가 되자 10 → 42 ms로 4배였어요.",
      "전체 GC(마크-컴팩트)도 살아 있는 양을 따라 늘어요. 이미 한 번 밀어 붙인 뒤라 옮길 게 적어 복사보다 덜 들었어요.",
      "그래서 '빨리 죽는 객체 많이'는 싸고, '오래 사는 객체 많이'가 비싸요. 이 관찰이 세대별 GC(16-04)의 출발점이에요."], [7])

# ── ⑧ 비교 ────────────────────────────────────────────────────────
COLS = [("방법", 60), ("일의 양", 164), ("단편화", 312), ("추가 공간", 374), ("옮김", 462), ("순환", 508), ("HotSpot에서", 556)]
for nm, x in COLS:
    a.add(a.text(x, 132, nm, size=11.3, weight="700", color=MUTED), show=[8])
ROWS = [("참조 카운팅", "대입할 때마다", "있음", "카운트", "✕", "✕", "안 씀 (순환을 못 치움)", "red"),
        ("마크-스윕", "살아 있는 것 + 힙 훑기", "있음", "표시 비트", "✕", "○", "CMS 옛 세대(14 제거)", "orange"),
        ("마크-컴팩트", "살아 있는 것 + 힙 여러 번", "없음", "전달 주소", "○", "○", "Serial·Parallel·G1 전체 GC", "purple"),
        ("복사", "살아 있는 것만", "없음", "비워 둔 공간", "○", "○", "젊은 GC 전부 · G1·ZGC 리전 비우기", "green")]
for k, row in enumerate(ROWS):
    y = 144 + k * 52
    line, fill = C[row[-1]]
    out = a.rect(48, y, 708, 44, fill, line, rx=6, sw=1.2) + a.text(60, y + 27, row[0], size=12, weight="700", color=line)
    for (nm, x), v in zip(COLS[1:], row[1:-1]):
        out += a.text(x, y + 27, v, size=10.6 if x == 556 else 11.2, color=SUB if x != 556 else TEXT, weight="700" if x == 556 else None)
    a.add(out, show=[8])
a.add(a.text(60, 372, "실제 GC는 섞어 써요: 젊은 세대는 복사, 옛 세대는 표시 + (가끔) 압축 — 그리고 '동시에'(16-05~16-09)", size=11.3, weight="700", color=TEXT), show=[8])
strip("정답은 없고 교환만 있다 — 시간 · 공간 · 멈춤", [8])
note(["자바의 GC는 전부 추적 GC예요. 순환을 신경 쓰지 않아도 되고, 대입마다 카운트를 고치는 비용도 없어요.",
      "단편화를 피하려고 결국 언젠가는 압축하거나 복사해요. 둘 다 객체를 옮기니 주소가 바뀌어요 — 자바에 포인터 산술이 없는 이유 중 하나예요.",
      "이 네 가지 위에 '세대 나누기(16-04)'와 '프로그램과 동시에 하기(16-05)'를 얹은 것이 현대 GC예요."], [8])

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "16-03_mark-sweep-compact.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
