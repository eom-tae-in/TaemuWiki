"""03-16 재귀와 호출 스택 — factorial(3)의 프레임이 쌓이고 빠지는 모습, 그리고 StackOverflowError"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 500
a = Anim(W, H, "재귀와 호출 스택", "factorial(3)의 프레임이 쌓였다가 빠지는 순서",
         "factorial(3)은 n이 1보다 크니 factorial(2)를 부르고, 그 프레임 위에 factorial(1)의 프레임이 쌓여요. "
         "n이 1이면 기저 조건으로 1을 돌려주고 프레임이 빠져요. 그러면 기다리던 factorial(2)가 2×1=2를, factorial(3)이 3×2=6을 "
         "차례로 돌려주며 빠져요. 기저 조건이 없으면 프레임이 끝없이 쌓여 스택 끝에 닿고 StackOverflowError가 나요.",
         scenes=[(2.6, "① main이 factorial(3)을 불러요 → 스택에 프레임 하나 (n = 3)"),
                 (2.6, "② n > 1이라 factorial(2)를 불러요 → n=3 프레임은 '3 × ?'로 기다려요"),
                 (2.6, "③ 또 factorial(1)을 불러요 → 프레임이 세 장 쌓였어요"),
                 (2.6, "④ n = 1은 기저 조건 → 더 부르지 않고 1을 돌려줘요"),
                 (2.8, "⑤ n=1 프레임이 빠지고, 기다리던 n=2가 2 × 1 = 2를 돌려줘요"),
                 (2.8, "⑥ n=2 프레임이 빠지고, n=3이 3 × 2 = 6을 돌려줘요"),
                 (2.4, "⑦ 모두 빠지고 main이 6을 받아요 — 쌓인 반대 순서로 풀렸어요"),
                 (3.4, "⑧ 기저 조건이 없으면 프레임이 끝없이 쌓여 스택 끝에 닿아요 → StackOverflowError")])

# 코드 패널
a.static(a.rect(20, 110, 320, 330, "#FFFFFF", C["gray"][0], rx=10, sw=1.2) +
         a.text(34, 132, "코드", size=12, weight="700", color=SUB))
CODE = ["static int factorial(int n) {", "    if (n <= 1) return 1;", "    return n * factorial(n - 1);", "}"]
LY = [170, 200, 230, 260]
HL = {1: 2, 2: 2, 3: 2, 4: 1, 5: 2, 6: 2}
for sc, li in HL.items():
    a.add(a.rect(28, LY[li] - 18, 304, 26, C["yellow"][1], C["yellow"][0], rx=5, sw=1.2), show=[sc])
for i, line in enumerate(CODE):
    a.top(a.text(36, LY[i], line, size=12.5, mono=True, weight="700" if i in (1, 2) else None))
a.add(a.text(36, 300, "int result = factorial(3);", size=12.5, mono=True, weight="700") +
      a.text(36, 324, "← main에서 부른 곳", size=11.5, color=MUTED), show=[1, 2, 3, 4, 5, 6, 7])
a.add(a.text(36, 300, "static void dive() {", size=12.5, mono=True, weight="700") +
      a.text(36, 324, "    dive();   // 기저 조건 없음!", size=12.5, mono=True, weight="700", color=C["red"][0]) +
      a.text(36, 348, "}", size=12.5, mono=True, weight="700"), show=[8])
a.add(a.text(36, 400, "기저 조건: 더 이상 부르지 않고 끝나는 경우", size=11.5, color=SUB) +
      a.text(36, 420, "재귀 호출: 문제를 한 칸 작게 해서 다시", size=11.5, color=SUB), show=[1, 2, 3, 4, 5, 6, 7])

# 스택 패널
a.static(a.rect(356, 110, 424, 330, C["blue"][1], C["blue"][0], rx=10, sw=1.3) +
         a.text(368, 132, "🟦 스택 (main 스레드)", size=12, weight="700", color=C["blue"][0]))
a.static(a.path_arrow("M 762 420 L 762 170", "gray", sw=1.2))
LIMIT_Y = 150
a.add(a.rect(372, LIMIT_Y - 1, 380, 2, C["red"][0], C["red"][0], rx=1, sw=0.5) +
      a.text(750, LIMIT_Y + 14, "스택 끝 (-Xss, 이 컴퓨터 기본 1MB)", size=10.5, color=C["red"][0], anchor="end"), show=[1, 2, 3, 4, 5, 6, 7, 8])

FX, FW, FH = 380, 360, 50
def fy(level):          # level 0 = main(맨 아래)
    return 380 - level * 60

def frame(level, title, right, color="blue", hl=False, right_color=TEXT):
    y = fy(level)
    line, fill = C["yellow"] if hl else C[color]
    out = a.rect(FX, y, FW, FH, "#FFFFFF" if not hl else fill, line, rx=8, sw=1.8 if hl else 1.3)
    out += a.text(FX + 14, y + 30, title, size=13.5, mono=True, weight="700")
    out += a.text(FX + FW - 14, y + 30, right, size=13, mono=True, weight="700", anchor="end", color=right_color)
    return out

# main
a.add(frame(0, "main", "result = ?"), show=[1, 2, 3, 4, 5, 6])
a.add(frame(0, "main", "result = 6", hl=True), show=[7])
# n=3
a.add(frame(1, "factorial(n=3)", "n ≤ 1? 아니요", hl=True), show=[1])
a.add(frame(1, "factorial(n=3)", "3 × ?  기다림", right_color=MUTED), show=[2, 3, 4, 5])
a.add(frame(1, "factorial(n=3)", "3 × 2 = 6 ↩", hl=True, right_color=C["green"][0]), show=[6])
# n=2
a.add(frame(2, "factorial(n=2)", "n ≤ 1? 아니요", hl=True), show=[2])
a.add(frame(2, "factorial(n=2)", "2 × ?  기다림", right_color=MUTED), show=[3, 4])
a.add(frame(2, "factorial(n=2)", "2 × 1 = 2 ↩", hl=True, right_color=C["green"][0]), show=[5])
# n=1
a.add(frame(3, "factorial(n=1)", "n ≤ 1? 예", hl=True), show=[3])
a.add(frame(3, "factorial(n=1)", "return 1 ↩", hl=True, right_color=C["green"][0]), show=[4])
a.add(a.badge(FX + 4, fy(4) + 24, "기저 조건!", "green"), show=[4])

# 돌려주는 화살표
a.add(a.path_arrow(f"M {FX + FW + 6} {fy(3) + 25} C {FX + FW + 26} {fy(3) + 30}, {FX + FW + 26} {fy(2) + 20}, {FX + FW + 6} {fy(2) + 25}", "green", sw=1.6) +
      a.text(FX + 210, fy(3) + 30, "1을 돌려줌", size=11.5, color=C["green"][0], weight="700"), show=[5])
a.add(a.path_arrow(f"M {FX + FW + 6} {fy(2) + 25} C {FX + FW + 26} {fy(2) + 30}, {FX + FW + 26} {fy(1) + 20}, {FX + FW + 6} {fy(1) + 25}", "green", sw=1.6) +
      a.text(FX + 210, fy(2) + 30, "2를 돌려줌", size=11.5, color=C["green"][0], weight="700"), show=[6])
a.add(a.path_arrow(f"M {FX + FW + 6} {fy(1) + 25} C {FX + FW + 26} {fy(1) + 30}, {FX + FW + 26} {fy(0) + 20}, {FX + FW + 6} {fy(0) + 25}", "green", sw=1.6) +
      a.text(FX + 210, fy(1) + 30, "6을 돌려줌", size=11.5, color=C["green"][0], weight="700"), show=[7])

# ⑧ 스택 오버플로
thin = ""
for k in range(14):
    y = 380 - 6 - k * 17
    if y < LIMIT_Y + 4:
        break
    thin += a.rect(FX, y, FW, 14, C["red"][1] if k > 10 else "#FFFFFF", C["red"][0] if k > 10 else C["blue"][0], rx=3, sw=1)
    thin += a.text(FX + 10, y + 11, "dive()", size=10, mono=True, color=SUB)
a.add(a.rect(FX, 392, FW, 38, "#FFFFFF", C["blue"][0], rx=6, sw=1.2) + a.text(FX + 14, 416, "main", size=13, mono=True, weight="700"), show=[8])
a.add(thin, show=[8])
a.add(a.box(FX + 40, 200, 280, 40, "red", "java.lang.StackOverflowError", size=13, bold=True), show=[8])
a.add(a.text(36, 400, "이 컴퓨터에서는 약 2만 단계에서 터졌어요", size=11.5, color=C["red"][0], weight="700") +
      a.text(36, 420, "(프레임 크기·JIT 여부에 따라 달라요)", size=11.5, color=SUB), show=[8])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("03-16_call-stack.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
