"""01-07 세 가지 실행 방식 — 컴파일러 / 인터프리터 / 자바(바이트코드 + JVM의 인터프리터·JIT)
시간 값은 _examples/01-07/Warmup.java를 JDK 25에서 실행한 결과(대략값)"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 540
a = Anim(W, H, "소스 코드를 실행하는 세 가지 방법", "컴파일러 · 인터프리터 · 자바(가상 머신 + JIT)",
         "컴파일러는 실행 전에 소스 전체를 기계어 실행 파일로 번역한다. 인터프리터는 실행하면서 한 줄씩 읽고 해석한다. "
         "자바는 javac가 바이트코드로 번역하고, JVM이 처음에는 인터프리터로 실행하며 횟수를 세다가 자주 실행되는 메서드를 "
         "JIT 컴파일러가 그 CPU의 기계어로 바꿔 이후에는 기계어로 실행한다.",
         scenes=[(3.5, "① 컴파일러: 실행 전에 통째로 기계어로 번역해 둬요 (C·Go·Rust)"),
                 (3.5, "② 인터프리터: 실행하면서 한 줄씩 읽고 해석해요 (셸 스크립트 등)"),
                 (3.0, "③ 자바 1단계: javac가 어느 CPU의 것도 아닌 바이트코드로 번역해요"),
                 (4.0, "④ 자바 2단계: JVM이 처음엔 해석하며 실행하고, 몇 번 불렸는지 세요"),
                 (4.0, "⑤ 자주 불리는 메서드는 JIT이 기계어로 바꿔요 → 그다음부터 빨라져요"),
                 (4.0, "⑥ 자바 = 미리 번역(이식성) + 해석(빠른 시작) + JIT(최고 속도)")])

ROWS = [("컴파일러", "C · C++ · Go · Rust", 62, 118),
        ("인터프리터", "셸 스크립트 · 초기 JavaScript", 192, 118),
        ("자바", "바이트코드 + JVM", 322, 150)]
for i, (name, ex, y, h) in enumerate(ROWS):
    a.static(a.panel(24, y, 752, h))
    a.static(a.text(40, y + 24, name, size=14, weight="700"))
    a.static(a.text(40 + len(name) * 15 + 8, y + 24, ex, size=11.5, color=MUTED))
# 지금 설명하는 줄 강조
HL = {1: [0], 2: [1], 3: [2], 4: [2], 5: [2], 6: [0, 1, 2]}
for s, rows in HL.items():
    for r in rows:
        _, _, y, h = ROWS[r]
        a.add(a.rect(24, y, 752, h, "none", C["yellow"][0], rx=10, sw=2.4), show=[s])

def arrow_lr(x1, x2, y, color="gray", label=None, show=None):
    svg = a.arrow(x1, y, x2, y, color)
    if label:
        svg += a.text((x1 + x2) / 2, y - 7, label, size=10.5, color=SUB, anchor="middle")
    a.add(svg, show=show)

# ── 1행: 컴파일러 ─────────────────────────────────────────────
y = 62 + 46
a.static(a.box(40, y, 110, 40, "gray", "소스 코드", mono=False))
a.static(a.box(200, y, 110, 40, "purple", "컴파일러", mono=False, bold=True))
a.static(a.box(360, y, 150, 40, "green", "실행 파일(기계어)", mono=False))
a.static(a.box(560, y, 90, 40, "gray", "CPU", mono=False, bold=True))
arrow_lr(150, 198, y + 20)
arrow_lr(310, 358, y + 20)
arrow_lr(510, 558, y + 20, "green")
a.add(a.badge(664, y + 8, "빠름", color="green", size=11.5), show=[1, 6])
a.add(a.text(40, y + 62, "실행 전에 한 번 번역해 두고, 실행할 때는 CPU가 기계어를 바로 실행해요 · 대신 CPU·OS마다 따로 빌드해요",
             size=11.5, color=SUB), show=[1, 6])

# ── 2행: 인터프리터 ───────────────────────────────────────────
y = 192 + 46
a.static(a.box(40, y, 110, 40, "gray", "소스 코드", mono=False))
a.static(a.rect(200, y - 8, 310, 56, "#FFFFFF", C["purple"][0], rx=8, sw=1.5))
a.static(a.text(214, y + 10, "인터프리터", size=12.5, weight="700", color=C["purple"][0]))
a.static(a.box(560, y, 90, 40, "gray", "CPU", mono=False, bold=True))
arrow_lr(150, 198, y + 20)
arrow_lr(510, 558, y + 20)
for k, line in enumerate(["1줄 읽기 → 해석 → 실행", "2줄 읽기 → 해석 → 실행", "3줄 읽기 → 해석 → 실행"]):
    a.add(a.text(214, y + 32, line, size=12, mono=False, color=TEXT), show=[2] if k == 0 else [])
for k, line in enumerate(["1줄 읽기 → 해석 → 실행", "반복할 때마다 또 해석"]):
    pass
a.add(a.text(214, y + 32, "한 줄 읽기 → 해석 → 실행 → 다음 줄 …", size=12, color=TEXT), show=[1, 3, 4, 5, 6])
a.add(a.badge(664, y + 8, "느림", color="red", size=11.5), show=[2, 6])
a.add(a.text(40, y + 62, "바로 실행되지만, 같은 줄도 반복할 때마다 다시 해석해요", size=11.5, color=SUB), show=[2, 6])

# ── 3행: 자바 ─────────────────────────────────────────────────
y = 322 + 44
a.static(a.box(40, y, 72, 40, "gray", ".java", bold=True))
a.static(a.box(136, y, 72, 40, "purple", "javac", bold=True))
a.static(a.box(232, y, 100, 40, "purple", ".class", bold=True))
a.static(a.text(282, y + 56, "바이트코드", size=10.5, color=MUTED, anchor="middle"))
arrow_lr(112, 134, y + 20)
arrow_lr(208, 230, y + 20)
# JVM 상자
JX, JW = 356, 290
a.static(a.rect(JX, y - 26, JW, 104, "#FFFFFF", C["blue"][0], rx=9, sw=1.6))
a.static(a.text(JX + 12, y - 9, "JVM", size=12.5, weight="700", color=C["blue"][0]))
arrow_lr(332, JX - 2, y + 20)
a.add(a.box(JX + 14, y, 120, 40, "gray", "인터프리터", mono=False), show=[1, 2, 3, 5, 6])
a.add(a.box(JX + 14, y, 120, 40, "yellow", "인터프리터", mono=False, bold=True), show=[4])
a.add(a.box(JX + 156, y, 120, 40, "gray", "JIT 컴파일러", mono=False), show=[1, 2, 3, 4])
a.add(a.box(JX + 156, y, 120, 40, "yellow", "JIT 컴파일러", mono=False, bold=True), show=[5, 6])
a.static(a.box(670, y, 90, 40, "gray", "CPU", mono=False, bold=True))
arrow_lr(JX + JW, 668, y + 20)
# 장면 ③: javac 강조
a.add(a.rect(130, y - 6, 208, 52, "none", C["yellow"][0], rx=8, sw=2.2, dash="5 3"), show=[3])
a.add(a.text(40, y + 78, "javac는 실행 전에 한 번 번역해요", size=11.5, color=SUB), show=[3])
a.add(a.text(40, y + 96, "어느 CPU에서나 같은 .class예요", size=11.5, color=SUB), show=[3])
# 장면 ④: 호출 횟수 카운터
a.add(a.text(JX + 14, y + 62, "work() 호출 횟수: 1 … 2 … 5 …", size=11.5, color=TEXT, weight="700"), show=[4])
a.add(a.text(JX + 14, y + 62, "work() 호출 횟수: 수십~수백 번 → \"뜨거운\" 메서드!", size=11.5, color=C["red"][0], weight="700"), show=[5])
# 장면 ⑤: 기계어로 바뀜
a.add(a.badge(JX + 150, y - 22, "work() → 기계어 ✓", color="green", size=10.5), show=[5, 6])
a.add(a.text(40, y + 78, "work() 한 번: 처음 약 240µs", size=11.5, color=SUB), show=[5])
a.add(a.text(40, y + 96, "→ 수백 번 뒤 약 10µs (20배 이상)", size=11.5, color=C["green"][0], weight="700"), show=[5])
a.add(a.badge(668, y - 30, "시작 빠름 + 나중엔 빠름", color="green", size=10.5), show=[6])
a.add(a.text(40, y + 78, "대가: JVM이 필요하고, 워밍업 전에는 느려요", size=11.5, color=SUB), show=[6])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("01-07_compiler-interpreter-vm.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
