"""03-11 배열 기초 — 배열은 힙의 객체, 변수에는 위치(참조), 원소는 연속된 칸"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 470
a = Anim(W, H, "배열은 메모리에 이렇게", "변수에는 위치표, 힙에는 연속된 칸 (⚙️ HotSpot, JDK 25)",
         "int[] scores = new int[3]은 힙에 머리말·길이·원소 3칸이 이어진 배열 객체를 만들고, 스택의 변수 scores에는 그 위치만 넣어요. "
         "scores[1]의 위치는 시작 + 16 + 1×4로 바로 계산돼요. int[] copy = scores는 배열이 아니라 위치만 복사해서 둘이 같은 배열을 가리키고, "
         "copy[0] = 99는 scores[0]도 바꿔요. String 배열의 칸에는 문자열 객체의 위치가 들어 있어요. scores[3]처럼 범위 밖을 읽으면 예외가 나요.",
         scenes=[(3.0, "① new int[3] → 힙에 배열 객체(기본값 0), 변수 scores에는 그 위치만"),
                 (3.0, "② scores[1] = 80 → 원소 위치를 곱셈 한 번으로 바로 계산해요"),
                 (2.8, "③ int[] copy = scores → 배열이 아니라 위치표를 복사해요"),
                 (2.8, "④ copy[0] = 99 → 같은 배열이라 scores[0]도 99"),
                 (3.0, "⑤ String[] 배열의 칸에는 문자열 객체의 위치가 들어 있어요"),
                 (2.8, "⑥ scores[3] → 3번 칸은 없어요 → ArrayIndexOutOfBoundsException")])

# 코드 줄
a.static(a.rect(20, 58, 760, 40, "#FFFFFF", C["gray"][0], rx=8, sw=1.2))
CODE = {1: "int[] scores = new int[3];", 2: "scores[1] = 80;", 3: "int[] copy = scores;",
        4: "copy[0] = 99;", 5: 'String[] names = {"자바", "공장"};', 6: "System.out.println(scores[3]);"}
for sc, code in CODE.items():
    a.add(a.text(36, 84, code, size=14.5, mono=True, weight="700"), show=[sc])

# 패널
a.static(a.rect(20, 112, 205, 300, C["blue"][1], C["blue"][0], rx=10, sw=1.3) +
         a.text(32, 132, "🟦 스택 (main 프레임)", size=12, weight="700", color=C["blue"][0]))
a.static(a.rect(240, 112, 540, 300, C["orange"][1], C["orange"][0], rx=10, sw=1.3) +
         a.text(252, 132, "🟧 힙", size=12, weight="700", color=C["orange"][0]))

def var(y, name, hl=False):
    col = "yellow" if hl else "blue"
    return (a.box(34, y, 176, 36, col, "", size=12) +
            a.text(46, y + 23, name, size=13, mono=True, weight="700") +
            a.text(176, y + 24, "●", size=14, color=C["blue"][0], anchor="middle"))

# 배열 1: scores
AX, AY = 262, 160
HW, LW, EW, EH = 82, 58, 64, 40
def arr_cells(vals, hl=None, ghost=False):
    out = a.rect(AX, AY, HW, EH, "#FFFFFF", C["gray"][0], rx=4, sw=1.2) + \
          a.text(AX + HW / 2, AY + 25, "머리말", size=11.5, anchor="middle", color=SUB)
    out += a.rect(AX + HW, AY, LW, EH, "#FFFFFF", C["gray"][0], rx=4, sw=1.2) + \
           a.text(AX + HW + LW / 2, AY + 25, "길이 3", size=11.5, anchor="middle", color=SUB)
    for i, v in enumerate(vals):
        x = AX + HW + LW + i * EW
        col = C["yellow"] if hl == i else C["orange"]
        out += a.rect(x, AY, EW, EH, col[1], col[0], rx=4, sw=1.6 if hl == i else 1.2)
        out += a.text(x + EW / 2, AY + 26, str(v), size=15, anchor="middle", mono=True, weight="700")
        out += a.text(x + EW / 2, AY + EH + 16, f"[{i}]", size=11.5, anchor="middle", mono=True, color=SUB)
    return out

OFFS = "".join(a.text(x, AY - 7, t, size=10.5, mono=True, color=MUTED) for x, t in [(AX, "+0"), (AX + HW, "+12"), (AX + HW + LW, "+16"), (AX + HW + LW + EW, "+20"), (AX + HW + LW + 2 * EW, "+24")])
a.add(OFFS, show=[1, 2, 3, 4, 6])
a.add(arr_cells([0, 0, 0]), show=[1])
a.add(arr_cells([0, 80, 0], hl=1), show=[2])
a.add(arr_cells([0, 80, 0]), show=[3])
a.add(arr_cells([99, 80, 0], hl=0), show=[4])
a.add(arr_cells([99, 80, 0]), show=[5, 6])

PTR = lambda y: a.path_arrow(f"M 186 {y + 18} C 225 {y + 18}, 230 {AY + 20}, {AX - 2} {AY + 20}", "blue", sw=1.6)
a.add(var(160, "scores") + PTR(160), show=[1, 2, 4, 5, 6])
a.add(var(160, "scores", hl=True) + PTR(160), show=[3])
a.add(var(214, "copy", hl=True) + a.path_arrow(f"M 186 232 C 228 232, 236 {AY + 32}, {AX - 2} {AY + 32}", "blue", sw=1.6), show=[3])
a.add(var(214, "copy") + a.path_arrow(f"M 186 232 C 228 232, 236 {AY + 32}, {AX - 2} {AY + 32}", "blue", sw=1.6), show=[4, 5, 6])

a.add(a.text(AX, 248, "기본값 0으로 채워진 연속된 칸 3개 — 크기는 만들 때 정해지고 못 바꿔요", size=12, color=SUB), show=[1])
a.add(a.text(AX, 248, "scores[1]의 위치 = 시작 + 16 + 1 × 4 = +20  → 찾아다니지 않고 바로 계산", size=12, color=SUB, weight="700"), show=[2])
a.add(a.text(AX, 248, "배열은 그대로 하나 — 위치표만 두 장이 됐어요 (scores == copy → true)", size=12, color=SUB, weight="700"), show=[3])
a.add(a.text(AX, 248, "copy로 바꿨는데 scores로 봐도 99 — 같은 배열이니까요", size=12, color=SUB, weight="700"), show=[4])

# ⑤ String 배열
BX, BY = 262, 282
def ref_array():
    out = a.rect(BX, BY, HW, EH, "#FFFFFF", C["gray"][0], rx=4, sw=1.2) + \
          a.text(BX + HW / 2, BY + 25, "머리말", size=11.5, anchor="middle", color=SUB)
    out += a.rect(BX + HW, BY, LW, EH, "#FFFFFF", C["gray"][0], rx=4, sw=1.2) + \
           a.text(BX + HW + LW / 2, BY + 25, "길이 2", size=11.5, anchor="middle", color=SUB)
    for i in range(2):
        x = BX + HW + LW + i * EW
        out += a.rect(x, BY, EW, EH, C["orange"][1], C["orange"][0], rx=4, sw=1.2)
        out += a.text(x + EW / 2, BY + 27, "●", size=14, anchor="middle", color=C["blue"][0])
        out += a.text(x + EW / 2, BY + EH + 16, f"[{i}]", size=11.5, anchor="middle", mono=True, color=SUB)
    out += a.box(470, 356, 110, 34, "purple", '"자바"', size=13, bold=True)
    out += a.box(620, 356, 110, 34, "purple", '"공장"', size=13, bold=True)
    x0 = BX + HW + LW + EW / 2
    out += a.path_arrow(f"M {x0} {BY + 30} C {x0} 350, 500 340, 520 354", "blue", sw=1.4)
    out += a.path_arrow(f"M {x0 + EW} {BY + 30} C {x0 + EW} 340, 650 330, 670 354", "blue", sw=1.4)
    return out
a.add(ref_array() + var(282, "names") +
      a.path_arrow(f"M 186 300 L {BX - 2} 300", "blue", sw=1.6), show=[5])
a.add(a.text(600, 294, "칸에는 문자열이 아니라", size=11.5, color=SUB) +
      a.text(600, 312, "문자열 객체의 위치(4바이트)", size=11.5, color=SUB, weight="700"), show=[5])

# ⑥ 범위 밖
GX = AX + HW + LW + 3 * EW
a.add(a.rect(GX, AY, EW, EH, "#FFF5F5", C["red"][0], rx=4, sw=1.6, dash="5 4") +
      a.text(GX + EW / 2, AY + 27, "✗", size=18, anchor="middle", color=C["red"][0], weight="700") +
      a.text(GX + EW / 2, AY + EH + 16, "[3]", size=11.5, anchor="middle", mono=True, color=C["red"][0]), show=[6])
a.add(a.box(262, 236, 500, 34, "red", "ArrayIndexOutOfBoundsException: Index 3 out of bounds for length 3", size=11.5, bold=True), show=[6])
a.add(a.text(262, 290, "JVM은 원소에 접근할 때마다 0 ≤ 인덱스 < 길이를 검사해요 (C처럼 남의 메모리를 읽지 않아요)", size=11.5, color=SUB), show=[6])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("03-11_array-memory.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
