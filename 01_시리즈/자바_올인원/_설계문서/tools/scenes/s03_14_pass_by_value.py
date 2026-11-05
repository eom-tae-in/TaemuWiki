"""03-14 (🏆) 자바는 항상 값으로 전달한다 — 기본형 복사, 참조값 복사, 재대입, swap 실패"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 520
a = Anim(W, H, "자바는 항상 값으로 전달한다", "넘어가는 건 언제나 '칸의 내용'의 복사본",
         "기본형을 넘기면 값 10이 새 프레임의 칸에 복사되어, 복사본을 바꿔도 원래 변수는 그대로예요. "
         "참조형을 넘기면 객체가 아니라 객체의 위치(참조)가 복사돼요. 그래서 복사된 위치로 객체 안을 고치면 원래 쪽에서도 보이지만, "
         "복사본에 새 객체의 위치를 넣으면 원래 변수는 여전히 옛 객체를 가리켜요. 같은 이유로 swap 메서드는 복사본끼리만 바꿀 뿐 "
         "호출한 쪽의 변수는 바꾸지 못해요.",
         scenes=[(2.6, "① 기본형: int n = 10 → main 프레임의 칸에 값 10이 직접 들어 있어요"),
                 (2.8, "② addOne(n) 호출 → 새 프레임의 매개변수 x에 값 10이 '복사'돼요"),
                 (3.0, "③ x = x + 1 → 복사본만 11. 돌아가면 x는 사라지고 n은 그대로 10"),
                 (2.8, "④ 참조형: Box box = new Box(10) → 칸에는 객체가 아니라 위치(●)만"),
                 (3.0, "⑤ fill(box) 호출 → 위치가 복사돼요. b와 box가 같은 객체를 가리켜요"),
                 (2.8, "⑥ b.v = 99 → 같은 객체를 고쳤으니 돌아가도 box.v는 99"),
                 (3.2, "⑦ replace(box)에서 b = new Box(7) → 복사본 b의 화살표만 새 객체로"),
                 (3.0, "⑧ 돌아가면 b는 사라져요. box는 여전히 Box(99), Box(7)은 아무도 안 가리켜요"),
                 (3.6, "⑨ swap(p, q) → 복사본 a·b의 화살표만 엇갈려요. p·q는 그대로 → swap 실패")])

# 코드 줄
a.static(a.rect(20, 58, 760, 40, "#FFFFFF", C["gray"][0], rx=8, sw=1.2))
CODE = {1: "int n = 10;", 2: "addOne(n);            // static void addOne(int x)",
        3: "x = x + 1;            // addOne 안에서", 4: "Box box = new Box(10);",
        5: "fill(box);            // static void fill(Box b)", 6: "b.v = 99;             // fill 안에서",
        7: "b = new Box(7);       // replace(Box b) 안에서", 8: "System.out.println(box.v);   // 99",
        9: "swap(p, q);           // { Box t = a; a = b; b = t; }"}
for sc, code in CODE.items():
    a.add(a.text(36, 84, code, size=14, mono=True, weight="700"), show=[sc])

# 패널
a.static(a.rect(20, 110, 320, 360, C["blue"][1], C["blue"][0], rx=10, sw=1.3) +
         a.text(32, 130, "🟦 스택 (main 스레드)", size=12, weight="700", color=C["blue"][0]))
a.static(a.rect(356, 110, 424, 360, C["orange"][1], C["orange"][0], rx=10, sw=1.3) +
         a.text(368, 130, "🟧 힙", size=12, weight="700", color=C["orange"][0]))

MF = (34, 330, 292, 126)     # main 프레임
CF = (34, 182, 292, 120)     # 호출된 메서드 프레임

def frame(f, title, color="blue", faded=False):
    x, y, w, h = f
    line = C["gray"][0] if faded else C[color][0]
    return (a.rect(x, y, w, h, "#FFFFFF", line, rx=8, sw=1.4, dash="5 4" if faded else None) +
            a.text(x + 12, y + 20, title, size=12, weight="700", color=MUTED if faded else C[color][0]))

def slot(f, row, name, value, hl=False, ref=False, faded=False):
    x, y, w, h = f
    yy = y + 32 + row * 42
    col = "yellow" if hl else ("gray" if faded else "blue")
    out = a.text(x + 16, yy + 22, name, size=13.5, mono=True, weight="700", color=MUTED if faded else TEXT)
    out += a.box(x + 120, yy, 156, 34, col, "", size=12)
    if ref:
        out += a.text(x + 246, yy + 23, "●", size=15, anchor="middle", color=C["blue"][0])
        out += a.text(x + 132, yy + 22, "위치", size=11, color=MUTED)
    else:
        out += a.text(x + 198, yy + 23, value, size=15, anchor="middle", mono=True, weight="700")
    return out

def anchor(f, row):
    x, y, w, h = f
    return (x + 262, y + 32 + row * 42 + 17)

def obj(x, y, label, color="orange", note=None):
    out = a.box(x, y, 150, 44, color, label, size=14, bold=True)
    if note:
        out += a.text(x + 75, y + 62, note, size=11, anchor="middle", color=MUTED)
    return out

def arrow(f, row, tx, ty, color="blue", dash=None):
    sx, sy = anchor(f, row)
    return a.path_arrow(f"M {sx} {sy} C {sx + 60} {sy}, {tx - 60} {ty}, {tx - 2} {ty}", color, sw=1.7, dash=dash)

# ── Part A: 기본형 ────────────────────────────────
a.add(frame(MF, "main 프레임"), show=[1, 2, 3, 4, 5, 6, 7, 8, 9])
a.add(slot(MF, 0, "n", "10"), show=[1, 2, 3])
a.add(frame(CF, "addOne 프레임") + slot(CF, 0, "x", "10", hl=True), show=[2])
a.add(a.path_arrow("M 190 362 C 150 340, 150 250, 190 230", "yellow", sw=2) +
      a.text(98, 300, "값 복사", size=12, color=C["yellow"][0], weight="700"), show=[2])
a.add(frame(CF, "addOne 프레임 (끝나면 사라짐)", faded=False) + slot(CF, 0, "x", "11", hl=True), show=[3])
a.add(a.text(372, 200, "기본형은 힙을 쓰지 않아요.", size=12.5, color=SUB) +
      a.text(372, 222, "칸 안에 값 자체가 있고, 넘길 때 그 값을 복사해요.", size=12.5, color=SUB), show=[1, 2])
a.add(a.text(372, 200, "x를 바꿔도 n과는 다른 칸이에요.", size=12.5, color=SUB, weight="700") +
      a.text(372, 222, "→ 돌아가면 n은 10 그대로", size=12.5, color=C["blue"][0], weight="700"), show=[3])

# ── Part B: 참조형 — 객체 안 고치기 ───────────────
BOX_X, BOX_Y = 590, 372
a.add(slot(MF, 0, "box", "", ref=True), show=[4, 5, 6, 7, 8])
a.add(obj(BOX_X, BOX_Y, "Box  v = 10"), show=[4, 5])
a.add(obj(BOX_X, BOX_Y, "Box  v = 99", color="yellow"), show=[6])
a.add(obj(BOX_X, BOX_Y, "Box  v = 99"), show=[7, 8])
a.add(arrow(MF, 0, BOX_X, BOX_Y + 22), show=[4, 5, 6, 7, 8])
a.add(frame(CF, "fill 프레임") + slot(CF, 0, "b", "", ref=True, hl=True) + arrow(CF, 0, BOX_X, BOX_Y + 10), show=[5])
a.add(frame(CF, "fill 프레임") + slot(CF, 0, "b", "", ref=True) + arrow(CF, 0, BOX_X, BOX_Y + 10), show=[6])
a.add(a.text(372, 200, "넘어간 건 객체가 아니라 '위치'의 복사본.", size=12.5, color=SUB, weight="700") +
      a.text(372, 222, "위치가 같으니 둘 다 같은 객체를 가리켜요.", size=12.5, color=SUB), show=[5])
a.add(a.text(372, 200, "b로 객체 안을 고치면", size=12.5, color=SUB) +
      a.text(372, 222, "box로 봐도 고쳐져 있어요(같은 객체).", size=12.5, color=SUB, weight="700"), show=[6])
a.add(a.text(372, 180, "객체 그 자체는 복사되지 않았어요", size=11.5, color=MUTED), show=[4])

# ── Part C: 재대입 ───────────────────────────────
NEW_X, NEW_Y = 590, 250
a.add(frame(CF, "replace 프레임") + slot(CF, 0, "b", "", ref=True, hl=True), show=[7])
a.add(obj(NEW_X, NEW_Y, "Box  v = 7", color="green") + arrow(CF, 0, NEW_X, NEW_Y + 22, color="green"), show=[7])
a.add(a.path_arrow(f"M {anchor(CF, 0)[0]} {anchor(CF, 0)[1]} C 360 260, 470 330, {BOX_X - 2} {BOX_Y + 10}", "gray", sw=1.4, dash="4 4"), show=[7])
a.add(a.text(372, 160, "복사본 b에 새 위치를 넣었을 뿐", size=12.5, color=SUB, weight="700") +
      a.text(372, 180, "box의 칸은 손대지 못해요", size=12.5, color=SUB), show=[7])
a.add(obj(NEW_X, NEW_Y, "Box  v = 7", color="gray", note="아무도 안 가리킴 → GC 대상"), show=[8])
a.add(frame(CF, "replace 프레임 — 사라짐", faded=True), show=[8])
a.add(a.text(372, 200, "box.v → 99", size=14, color=C["blue"][0], weight="700", mono=True), show=[8])

# ── Part D: swap ─────────────────────────────────
P_X, P_Y, Q_X, Q_Y = 420, 380, 610, 380
a.add(slot(MF, 0, "p", "", ref=True) + slot(MF, 1, "q", "", ref=True) +
      obj(P_X, P_Y, "Box  v = 1") + obj(Q_X, Q_Y, "Box  v = 2"), show=[9])
a.add(a.path_arrow(f"M {anchor(MF, 0)[0]} {anchor(MF, 0)[1]} C 360 {anchor(MF, 0)[1]}, 380 {P_Y + 14}, {P_X - 2} {P_Y + 14}", "blue", sw=1.7) +
      a.path_arrow(f"M {anchor(MF, 1)[0]} {anchor(MF, 1)[1]} C 380 {anchor(MF, 1)[1] + 30}, 560 470, {Q_X + 40} {Q_Y + 46}", "blue", sw=1.7), show=[9])
a.add(frame(CF, "swap 프레임") + slot(CF, 0, "a", "", ref=True, hl=True) + slot(CF, 1, "b", "", ref=True, hl=True), show=[9])
a.add(a.path_arrow(f"M {anchor(CF, 0)[0]} {anchor(CF, 0)[1]} C 450 {anchor(CF, 0)[1]}, 640 300, {Q_X + 60} {Q_Y - 2}", "red", sw=1.7) +
      a.path_arrow(f"M {anchor(CF, 1)[0]} {anchor(CF, 1)[1]} C 400 {anchor(CF, 1)[1]}, 470 320, {P_X + 60} {P_Y - 2}", "red", sw=1.7), show=[9])
a.add(a.text(372, 160, "a는 Box(2), b는 Box(1)로 엇갈렸지만", size=12.5, color=C["red"][0], weight="700") +
      a.text(372, 180, "p·q의 칸은 그대로 → 돌아가면 아무 일도 없었던 셈", size=12.5, color=SUB), show=[9])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("03-14_pass-by-value.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
