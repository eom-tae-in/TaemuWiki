"""02-08 자바 프로그램의 일생 (🏆) — 컴파일 → JVM 시작 → 클래스 로딩 → 스택·힙 → JIT → GC → 종료
수치는 _examples/02-08/Life.java를 JDK 25에서 실행한 로그 그대로"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
a = Anim(W, H, "자바 프로그램의 일생", "Life.java가 시작해서 끝날 때까지 (JDK 25)",
         "javac가 Life.java를 Life.class로 번역한다. java를 실행하면 JVM이 메서드 영역·힙·스택을 마련하고 GC·JIT 스레드를 띄운다. "
         "클래스 로더가 Life를 메서드 영역에 올리고, main 스레드의 스택에 main 프레임이 생긴다. new Item은 힙에 객체를 만들고 "
         "price() 호출은 프레임을 쌓았다 뺀다. 자주 불리는 price()는 JIT이 기계어로 바꾸고, 다 쓴 Item들은 GC가 치운다. "
         "main이 끝나면 JVM도 끝난다.",
         scenes=[(2.5, "① javac가 Life.java를 바이트코드(Life.class)로 번역해요"),
                 (3.0, "② java Life → JVM이 시작하며 메모리 영역을 나누고 GC·JIT 일꾼을 띄워요"),
                 (2.5, "③ 클래스 로더가 Life.class를 메서드 영역에 올려요 (처음 필요할 때)"),
                 (2.5, "④ main 스레드의 스택에 main 프레임이 생겨요 — 지역 변수 total, i"),
                 (3.0, "⑤ new Item은 힙에, price() 호출은 스택에 프레임을 쌓았다가 빼요"),
                 (2.5, "⑥ 수만 번 불린 price()는 JIT이 기계어로 바꿔요 → 빨라져요"),
                 (3.0, "⑦ 다 쓴 Item 객체들은 아무도 안 가리켜요 → GC가 치워요"),
                 (3.0, "⑧ main이 끝나면 → 남은 일꾼(데몬 아닌 스레드)이 없으니 JVM도 종료")])

# ── 위: 컴파일 파이프라인 ─────────────────────────────────────
a.static(a.box(28, 66, 92, 34, "gray", "Life.java", size=12, bold=True))
a.static(a.box(146, 66, 70, 34, "purple", "javac", size=12, bold=True))
a.static(a.box(242, 66, 96, 34, "purple", "Life.class", size=12, bold=True))
a.static(a.box(364, 66, 98, 34, "gray", "java Life", size=12, bold=True))
a.static(a.arrow(120, 83, 144, 83, "purple") + a.arrow(216, 83, 240, 83, "purple") + a.arrow(338, 83, 362, 83, "gray"))
a.add(a.rect(22, 60, 322, 46, "none", C["yellow"][0], rx=9, sw=2.2), show=[1])
a.add(a.rect(358, 60, 110, 46, "none", C["yellow"][0], rx=9, sw=2.2), show=[2])
a.add(a.text(486, 88, "번역은 실행 전에 한 번 (02-07)", size=12, color=SUB), show=[1])
a.add(a.text(486, 88, "OS가 프로세스를 만들고 JVM이 깨어나요", size=12, color=SUB), show=[2])
a.add(a.text(486, 88, "JVM 시작 전 핵심 클래스 400개쯤을 먼저 불러요", size=12, color=SUB), show=[3])

# ── JVM 큰 판 ────────────────────────────────────────────────
JV = [2, 3, 4, 5, 6, 7, 8]
a.add(a.rect(20, 118, 760, 362, "#FFFFFF", C["blue"][0], rx=12, sw=1.6) +
      a.text(34, 138, "JVM (프로세스 하나)", size=12.5, weight="700", color=C["blue"][0]), show=JV)

# 메서드 영역
a.add(a.rect(34, 148, 228, 118, C["purple"][1], C["purple"][0], rx=9, sw=1.4) +
      a.text(46, 168, "🟪 메서드 영역 (Metaspace)", size=12, weight="700", color=C["purple"][0]), show=JV)
a.add(a.text(46, 192, "String · Object … (먼저 올라옴)", size=10.5, color=MUTED), show=JV)
a.add(a.box(46, 204, 92, 26, "purple", "Life", size=12, bold=True) +
      a.text(46, 252, "main(), price() 코드 · static calls", size=10.5, color=SUB), show=[3, 4, 5, 6, 7, 8])
a.add(a.box(148, 204, 100, 26, "purple", "Life$Item", size=11.5, bold=True), show=[5, 6, 7, 8])

# 실행 엔진
a.add(a.rect(34, 278, 228, 190, C["gray"][1], C["gray"][0], rx=9, sw=1.4) +
      a.text(46, 298, "⚙️ 실행 엔진과 일꾼들", size=12, weight="700", color=SUB), show=JV)
a.add(a.box(46, 310, 96, 28, "gray", "인터프리터", mono=False, size=11.5), show=[2, 3, 5, 6, 7, 8])
a.add(a.box(46, 310, 96, 28, "yellow", "인터프리터", mono=False, size=11.5, bold=True), show=[4])
a.add(a.box(152, 310, 98, 28, "gray", "JIT(C1·C2)", mono=False, size=11.5), show=[2, 3, 4, 5, 7, 8])
a.add(a.box(152, 310, 98, 28, "yellow", "JIT(C1·C2)", mono=False, size=11.5, bold=True), show=[6])
a.add(a.box(46, 348, 96, 28, "gray", "GC(G1)", mono=False, size=11.5), show=[2, 3, 4, 5, 6, 8])
a.add(a.box(46, 348, 96, 28, "yellow", "GC(G1)", mono=False, size=11.5, bold=True), show=[7])
a.add(a.box(152, 348, 98, 28, "gray", "클래스 로더", mono=False, size=11.5), show=[2, 4, 5, 6, 7, 8])
a.add(a.box(152, 348, 98, 28, "yellow", "클래스 로더", mono=False, size=11.5, bold=True), show=[3])
a.add(a.box(46, 386, 204, 28, "green", "price() → 기계어 ✓", size=11.5, bold=True), show=[6, 7, 8])
a.add(a.text(46, 446, "운영체제가 보는 스레드 약 19개 (01-08)", size=10.5, color=MUTED), show=JV)

# 스택 (main 스레드)
SX, SW = 278, 168
a.add(a.rect(SX, 148, SW, 320, C["blue"][1], C["blue"][0], rx=9, sw=1.4) +
      a.text(SX + 12, 168, "🟦 스택 (main 스레드)", size=12, weight="700", color=C["blue"][0]), show=JV)
a.add(a.text(SX + 12, 196, "(아직 비어 있음)", size=11, color=MUTED), show=[2, 3])

def frame(y, title, rows, color="blue", hl=False):
    line, fill = C["yellow"] if hl else C[color]
    h = 26 + len(rows) * 20
    out = a.rect(SX + 10, y, SW - 20, h, "#FFFFFF", line, rx=6, sw=1.6 if hl else 1.3)
    out += a.text(SX + 20, y + 18, title, size=11.5, weight="700", color=C[color][0])
    for k, r in enumerate(rows):
        out += a.text(SX + 24, y + 38 + k * 20, r, size=11, mono=True, color=TEXT)
    return out

a.add(frame(370, "main 프레임", ["total = 0", "i = 0"]), show=[4])
a.add(frame(350, "main 프레임", ["total = 49", "i = 1", "item = ●──"]), show=[5])
a.add(frame(286, "price 프레임", ["item = ●──"], hl=True), show=[5])
a.add(frame(350, "main 프레임", ["total = …", "i = 21704", "item = ●──"]), show=[6])
a.add(frame(350, "main 프레임", ["total = …", "i = 145231", "item = ●──"]), show=[7])
a.add(a.text(SX + 12, 400, "main 프레임이 빠졌어요", size=11.5, color=MUTED), show=[8])

# 힙
HX, HW = 460, 306
a.add(a.rect(HX, 148, HW, 320, C["orange"][1], C["orange"][0], rx=9, sw=1.4) +
      a.text(HX + 12, 168, "🟧 힙 (모든 객체)", size=12, weight="700", color=C["orange"][0]), show=JV)
a.add(a.text(HX + 12, 196, "최대 64MB(-Xmx64m)를 예약만 해 둬요", size=11, color=MUTED), show=[2, 3])
a.add(a.text(HX + 12, 216, "(01-09: 예약 ≠ 실제 RAM)", size=11, color=MUTED), show=[2])
a.add(a.box(HX + 16, 212, 120, 26, "orange", "Class 객체: Life", size=11), show=[3, 4, 5, 6, 7, 8])
a.add(a.text(HX + 142, 223, "← static calls는 여기에", size=12, color=SUB) + a.text(HX + 156, 239, "(⚙️ HotSpot 기준)", size=12, color=SUB), show=[3])

def obj(x, y, label, color="orange"):
    return a.box(x, y, 92, 26, color, label, size=11, bold=True)

# 장면 5: 새 Item 하나 + 참조 화살표
a.add(obj(HX + 160, 300, "Item(1)"), show=[5])
a.add(a.path_arrow(f"M {SX + 110} 412 C {SX + 170} 412, {HX + 120} 330, {HX + 158} 316", "blue", sw=1.4), show=[5])
a.add(a.path_arrow(f"M {SX + 110} 326 C {SX + 160} 326, {HX + 120} 312, {HX + 158} 310", "blue", sw=1.4), show=[5])
# 장면 6~7: 객체가 잔뜩
GRID = [(HX + 16 + (k % 3) * 98, 252 + (k // 3) * 34) for k in range(15)]
for k, (x, y) in enumerate(GRID):
    a.add(obj(x, y, f"Item…", "gray"), show=[6])
    a.add(obj(x, y, f"Item…", "red"), show=[7] if k != 14 else [])
a.add(obj(HX + 16 + 2 * 98, 252 + 4 * 34, "Item ✓", "green"), show=[7])
a.add(a.text(HX + 12, 448, "15M → 1M  (GC 한 번, 약 1ms)", size=12, weight="700", color=C["red"][0]), show=[7])
a.add(a.text(HX + 12, 448, "한 바퀴 쓰고 버린 Item이 쌓여요", size=11.5, color=SUB), show=[6])
a.add(a.text(HX + 12, 300, "합계 = 14850000", size=13, weight="700", mono=True), show=[8])
a.add(a.text(HX + 12, 324, "price() 호출 = 300000번", size=12, mono=True), show=[8])
a.add(a.text(HX + 12, 360, "프로세스가 끝나면 이 메모리는", size=11.5, color=SUB), show=[8])
a.add(a.text(HX + 12, 380, "통째로 운영체제에 돌아가요", size=11.5, color=SUB), show=[8])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("02-08_java-program-life.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
