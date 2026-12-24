"""15-04 바이트코드 기초 — 지역 변수 배열과 오퍼랜드 스택으로 calc(3, 4) 실행"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = "\u00a0"
a = Anim(W, H, "스택 기계로 계산하기", "Operand Stack & Local Variables",
         "JVM 바이트코드는 레지스터 대신 오퍼랜드 스택을 쓰는 스택 기계 명령이에요. 메서드를 부르면 프레임이 생기고, "
         "프레임에는 번호로 찾는 지역 변수 배열과 계산용 오퍼랜드 스택이 있어요. calc(3, 4)는 a + b * 2 - 1을 계산해요. "
         "iload는 지역 변수를 스택에 올리고, iconst는 상수를 올리고, imul·iadd·isub는 위의 두 값을 꺼내 계산한 결과를 다시 올려요. "
         "istore는 스택 맨 위 값을 꺼내 지역 변수에 넣고, ireturn은 맨 위 값을 호출한 쪽 프레임의 스택으로 넘겨요. "
         "명령에 피연산자 위치를 적을 필요가 없어서 명령 하나가 평균 2바이트 남짓으로 짧아요.",
         scenes=[(4.4, "① 프레임 = 지역 변수 배열(번호로 찾기) + 오퍼랜드 스택(계산 판)"),
                 (3.8, "② iload_0, iload_1 — 지역 변수 a, b를 스택에 올려요"),
                 (3.4, "③ iconst_2 — 상수 2를 올려요"),
                 (3.8, "④ imul — 위의 두 값(4, 2)을 꺼내 곱한 8을 올려요"),
                 (3.8, "⑤ iadd — 3과 8을 꺼내 더한 11을 올려요"),
                 (3.8, "⑥ istore_2 — 맨 위 11을 꺼내 지역 변수 2번(c)에"),
                 (4.0, "⑦ iload_2, iconst_1, isub — 11 − 1 = 10"),
                 (4.2, "⑧ ireturn — 10을 호출한 쪽 스택으로 넘기고 프레임은 사라져요"),
                 (5.0, "⑨ 스택 기계 vs 레지스터 기계")])

ALL = list(range(1, 10))
F = list(range(1, 9))


def strip(code, show, size=12.4):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# ── 코드 목록 ────────────────────────────────────────────────────────
CODE = ["iload_0", "iload_1", "iconst_2", "imul", "iadd", "istore_2", "iload_2", "iconst_1", "isub", "ireturn"]
a.add(a.text(44, 126, "calc의 바이트코드 (10바이트)", size=11.5, weight="700", color=C["purple"][0]), show=F)
LY = 140
for k, op in enumerate(CODE):
    a.add(a.text(52, LY + 14 + k * 24, str(k), size=11, color=MUTED, mono=True) + a.text(76, LY + 14 + k * 24, op, size=12, mono=True, weight="700", color=C["purple"][0]), show=F)
HL = {2: [0, 1], 3: [2], 4: [3], 5: [4], 6: [5], 7: [6, 7, 8], 8: [9]}
for sc, lines in HL.items():
    y0 = LY - 2 + lines[0] * 24
    a.add(a.rect(44, y0, 170, 24 * len(lines), C["yellow"][1], C["yellow"][0], rx=6, sw=1.6), show=[sc])
# 하이라이트가 글자를 덮지 않도록 글자를 한 번 더 위에
for k, op in enumerate(CODE):
    a.add(a.text(52, LY + 14 + k * 24, str(k), size=11, color=MUTED, mono=True) + a.text(76, LY + 14 + k * 24, op, size=12, mono=True, weight="700", color=C["purple"][0]), show=[2, 3, 4, 5, 6, 7, 8])
a.add(a.text(140, LY + 14, "◀ PC", size=12, weight="700", color=C["blue"][0]), show=[1])

# ── 지역 변수 배열 ───────────────────────────────────────────────────
a.add(a.text(250, 126, "지역 변수 배열 (max_locals = 3)", size=11.5, weight="700", color=C["blue"][0]), show=F)
SX = [250, 336, 422]
for k, (nm, val) in enumerate([("a", "3"), ("b", "4")]):
    a.add(a.rect(SX[k], 138, 78, 54, C["blue"][1], C["blue"][0], rx=6, sw=1.5)
          + a.text(SX[k] + 8, 152, str(k), size=10, color=MUTED, mono=True)
          + a.text(SX[k] + 39, 182, f"{nm} = {val}", size=13, anchor="middle", weight="700", color=C["blue"][0], mono=True), show=F)
a.add(a.rect(SX[2], 138, 78, 54, C["blue"][1], C["blue"][0], rx=6, sw=1.5) + a.text(SX[2] + 8, 152, "2", size=10, color=MUTED, mono=True), show=F)
a.add(a.text(SX[2] + 39, 182, "c = ?", size=13, anchor="middle", weight="700", color=MUTED, mono=True), show=[1, 2, 3, 4, 5])
a.add(a.text(SX[2] + 39, 182, "c = 11", size=13, anchor="middle", weight="700", color=C["blue"][0], mono=True), show=[6, 7, 8])
a.add(a.rect(SX[2] - 3, 135, 84, 60, "none", C["yellow"][0], rx=8, sw=3), show=[6])
a.add(a.rect(SX[0] - 3, 135, 170, 60, "none", C["yellow"][0], rx=8, sw=3), show=[2])

# ── 오퍼랜드 스택 ───────────────────────────────────────────────────
a.add(a.text(600, 126, "오퍼랜드 스택 (max_stack = 3)", size=11.5, weight="700", color=C["orange"][0], anchor="middle"), show=F)
a.add(a.path_arrow("M 530 368 L 530 368", "gray"), show=[])  # placeholder
a.add(a.rect(526, 142, 148, 231, "#FFFFFF", C["gray"][0], rx=6, sw=1.4, dash="5 3")
      + a.text(600, 387.5, "바닥", size=12, anchor="middle", color=MUTED), show=F)
CY = [326, 280, 234]  # 아래부터


def cell(k, val, show, col="orange"):
    line, fill = C[col]
    a.add(a.rect(536, CY[k], 128, 40, fill, line, rx=6, sw=1.6) + a.text(600, CY[k] + 26, val, size=16, anchor="middle", weight="700", color=line, mono=True), show=show)


cell(0, "3", [2, 3, 4])
cell(1, "4", [2, 3])
cell(2, "2", [3])
cell(1, "8", [4])
cell(0, "11", [5])
cell(0, "10", [7, 8])

# 계산 설명
a.add(a.text(380, 262, "4 × 2 = 8", size=18, anchor="middle", weight="700", color=C["green"][0], mono=True)
      + a.text(380, 288, "위의 두 값을 꺼내 곱하고 결과를 올려요", size=11.5, anchor="middle", color=SUB), show=[4])
a.add(a.text(380, 262, "3 + 8 = 11", size=18, anchor="middle", weight="700", color=C["green"][0], mono=True)
      + a.text(380, 288, "명령에 '어디서 꺼낼지'가 없어요 — 언제나 맨 위", size=11.5, anchor="middle", color=SUB), show=[5])
a.add(a.path_arrow("M 536 346 C 500 330, 480 230, 462 198", "blue", sw=2.2), show=[6])
a.add(a.text(380, 262, "11 − 1 = 10", size=18, anchor="middle", weight="700", color=C["green"][0], mono=True)
      + a.text(380, 288, "iload_2로 c를 올리고 1을 올린 뒤 isub", size=11.5, anchor="middle", color=SUB), show=[7])
a.add(a.path_arrow("M 380 236 L 380 210", "gray", sw=1.6), show=[])
# ⑧ 호출한 쪽
a.add(a.rect(250, 300, 250, 74, C["gray"][1], C["gray"][0], rx=8, sw=1.4)
      + a.text(262, 320, "호출한 쪽(main) 프레임의 오퍼랜드 스택", size=11, weight="700", color=MUTED)
      + a.rect(338, 330, 74, 32, C["orange"][1], C["orange"][0], rx=6, sw=1.6) + a.text(375, 352, "10", size=15, anchor="middle", weight="700", color=C["orange"][0], mono=True), show=[8])
a.add(a.path_arrow("M 536 346 C 500 356, 450 350, 414 346", "orange", sw=2.2), show=[8])
a.add(a.rect(240, 132, 444, 66, "#FFFFFF", "none", rx=0) , show=[])

# ── 띠와 해설 ───────────────────────────────────────────────────────
strip("static int calc(int a, int b) { int c = a + b * 2; return c - 1; }   calc(3, 4)", [1, 2, 3, 4, 5, 6, 7, 8], size=11.6)
note(["메서드를 부르면 프레임이 생겨요. 인자 a=3, b=4는 지역 변수 0번·1번 칸에 미리 들어 있어요.",
      "지역 변수 배열은 번호로 찾는 칸, 오퍼랜드 스택은 계산하는 판이에요. 크기는 javac가 미리 계산해",
      "클래스 파일에 적어 둬요(max_locals 3, max_stack 3). 인스턴스 메서드라면 0번 칸이 this예요."], [1])
note(["iload_0은 '0번 칸의 int를 스택에 올려라'. 번호가 0~3이면 칸 번호까지 품은 1바이트 명령이에요.",
      "명령 이름의 i는 int라는 뜻이에요. long은 l, double은 d, 참조는 a로 시작해요(lload, dload, aload).",
      "byte·short·char·boolean 전용 명령은 거의 없어요 — 스택에서는 모두 int로 다뤄요."], [2])
note(["iconst_2는 상수 2를 올리는 1바이트 명령이에요. -1~5는 이런 전용 명령이 있고,",
      "더 큰 수는 bipush(1바이트 값), sipush(2바이트 값), ldc(상수 풀에서)로 올려요."], [3])
note(["imul은 스택 맨 위 두 값을 꺼내(pop) 곱하고 결과를 올려요(push). 피연산자 위치를 적지 않으니",
      "명령이 1바이트로 끝나요. 레지스터 기계라면 '어느 레지스터와 어느 레지스터'를 적어야 해요."], [4])
note(["b * 2를 먼저 계산한 건 javac가 연산자 우선순위대로 명령을 늘어놓았기 때문이에요.",
      "스택 기계에서는 식을 '후위 표기'(a b 2 × +)로 바꾼 순서가 곧 명령 순서예요."], [5])
note(["istore_2는 맨 위 값을 꺼내 지역 변수 2번 칸에 넣어요. 소스의 c라는 이름은 사라지고 번호만 남아요",
      "(이름은 -g로 컴파일할 때 LocalVariableTable 속성에만). 이제 스택은 비었어요."], [6])
note(["다시 c를 올리고(iload_2) 1을 올려(iconst_1) 빼요(isub). 장난감 인터프리터로 진짜 calc의",
      "바이트를 하나씩 실행해 보니 스택이 [3] → [3,4] → [3,4,2] → [3,8] → [11] → [] → [11] → [11,1] → [10]이었어요."], [7])
note(["ireturn은 맨 위 10을 꺼내 호출한 쪽 프레임의 오퍼랜드 스택에 올리고, calc의 프레임은 통째로 사라져요.",
      "인자를 넘길 때는 반대로, 호출한 쪽 스택의 값들이 새 프레임의 지역 변수 0번, 1번 칸으로 옮겨가요(15-06)."], [8])

# ── ⑨ 비교 ──────────────────────────────────────────────────────────
a.add(a.rect(32, 112, 736, 274, "#FFFFFF", "none", rx=8), show=[9])
a.add(a.text(52, 140, "스택 기계 — JVM 바이트코드", size=13, weight="700", color=C["purple"][0])
      + a.text(52, 166, "iload_0 · iload_1 · iconst_2 · imul · iadd", size=12, mono=True, color=TEXT)
      + a.text(52, 188, "istore_2 · iload_2 · iconst_1 · isub · ireturn", size=12, mono=True, color=TEXT)
      + a.text(52, 214, "명령 10개 · 10바이트 · 피연산자 위치를 적지 않음", size=11.5, color=SUB)
      + a.text(52, 236, "어떤 CPU에서든 같은 파일", size=11.5, color=SUB), show=[9])
a.add(a.text(420, 140, "레지스터 기계 — x86-64로 직접 쓴다면", size=13, weight="700", color=C["green"][0])
      + a.text(420, 166, "lea eax, [rdi + rsi*2 - 1]", size=12, mono=True, color=TEXT)
      + a.text(420, 188, "ret", size=12, mono=True, color=TEXT)
      + a.text(420, 214, "명령 2개 · 레지스터 번호를 명령에 적음", size=11.5, color=SUB)
      + a.text(420, 236, "CPU마다 명령과 레지스터가 다름", size=11.5, color=SUB), show=[9])
a.add(a.rect(52, 256, 696, 116, C["yellow"][1], C["yellow"][0], rx=8, sw=1.3)
      + a.text(68, 280, "실측: java.base의 모든 메서드 = 명령 196만 개, 평균 1.92바이트", size=12, weight="700", color=TEXT)
      + a.text(68, 304, "가장 많이 쓰인 명령: dup 7.5% · aload_0 7.4% · invokevirtual 6.0% · bipush 4.6% · getfield 3.7%", size=11.5, color=SUB)
      + a.text(68, 328, "스택 기계는 파일이 작고 어디서나 같지만, 그대로 실행하면 느려요 —", size=11.5, color=SUB)
      + a.text(68, 352, "그래서 JIT이 실행 중에 레지스터 기계의 기계어로 다시 번역해요(17장).", size=11.5, color=SUB), show=[9])
strip("스택 기계: 짧고 이식성 좋음 · 레지스터 기계: 빠름 → JVM은 둘 다 (인터프리터 + JIT)", [9])
note(["JVM이 스택 기계를 고른 건 '어떤 CPU에서도 같은 클래스 파일'과 '작은 파일'을 위해서예요.",
      "레지스터가 몇 개인지 가정하지 않으니 어느 CPU에나 옮기기 쉽고, 명령이 짧아 네트워크로 받기 좋았어요.",
      "속도는 JIT이 맡아요. 같은 생각의 파이썬·.NET도 스택 기계, 안드로이드 ART(DEX)는 레지스터 기계예요."], [9])

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "15-04_stack.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
