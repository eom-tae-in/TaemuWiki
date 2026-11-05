"""04-05 static 완전 정복 — static은 클래스와 함께(첫 사용 때 한 번), 인스턴스 필드는 객체와 함께"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 520
a = Anim(W, H, "static은 어디에, 언제", "클래스에 하나 vs 객체마다 하나 (⚙️ HotSpot, JDK 25)",
         "프로그램이 시작돼도 Counter는 아직 없어요. Counter.total을 처음 쓰는 순간 설계도가 메타스페이스에, "
         "Class 객체가 힙에 생기고, static 칸 total은 처음엔 0이에요. 초기화가 total을 100으로 만들고, 이 일은 한 번뿐이에요. "
         "new Counter()를 할 때마다 count 칸을 가진 객체가 생기지만 total은 여전히 Class 객체 안의 하나예요. "
         "a.inc()는 a의 count와 모두의 total을 올려요. static 메서드 report()는 this 없이 total만 봐요. "
         "객체를 버려도 total은 클래스가 살아 있는 한 남아요.",
         scenes=[(2.6, "① 프로그램 시작 — Counter는 아직 어디에도 없어요 (static도 아직 없음)"),
                 (3.2, "② Counter를 처음 사용 → 설계도는 메타스페이스, Class 객체는 힙. static 칸 total = 0"),
                 (2.8, "③ 클래스 초기화: total = 100 실행. 프로그램 전체에서 딱 한 번"),
                 (2.8, "④ new Counter() → 객체 ① 안에 인스턴스 칸 count"),
                 (3.0, "⑤ 객체 ② 생성 → count는 객체마다 하나, total은 여전히 하나"),
                 (3.0, "⑥ a.inc() → a의 count만 +1, 모두가 함께 쓰는 total도 +1"),
                 (3.0, "⑦ Counter.report() → static 메서드는 this 없이 Class 쪽 칸만 봐요"),
                 (3.2, "⑧ a = b = null → 객체는 GC 대상, total은 클래스가 살아 있는 한 계속")])

a.static(a.rect(20, 58, 760, 40, "#FFFFFF", C["gray"][0], rx=8, sw=1.2))
CODE = {1: "public static void main(String[] args) { …",
        2: "int t = Counter.total;        // 첫 사용",
        3: "static int total = 100;       // (Counter 안) 초기화",
        4: "Counter a = new Counter();",
        5: "Counter b = new Counter();",
        6: "a.inc();        // count++; total++;",
        7: "Counter.report();      // static 메서드",
        8: "a = null;  b = null;"}
for sc, code in CODE.items():
    a.add(a.text(36, 84, code, size=14, mono=True, weight="700"), show=[sc])

a.static(a.rect(20, 110, 290, 170, C["purple"][1], C["purple"][0], rx=10, sw=1.3) +
         a.text(32, 130, "🟪 메서드 영역 (메타스페이스)", size=12, weight="700", color=C["purple"][0]))
a.static(a.rect(20, 292, 290, 178, C["blue"][1], C["blue"][0], rx=10, sw=1.3) +
         a.text(32, 312, "🟦 스택 (main 프레임)", size=12, weight="700", color=C["blue"][0]))
a.static(a.rect(326, 110, 454, 360, C["orange"][1], C["orange"][0], rx=10, sw=1.3) +
         a.text(338, 130, "🟧 힙", size=12, weight="700", color=C["orange"][0]))

# ① 빈 상태 안내
a.add(a.text(165, 200, "(Counter 설계도 없음)", size=12, color=MUTED, anchor="middle") +
      a.text(553, 200, "(Counter 관련 객체 없음)", size=12, color=MUTED, anchor="middle"), show=[1])

# 설계도 카드
def klass(hl=False):
    line, fill = C["yellow"] if hl else ("#7048E8", "#FFFFFF")
    out = a.rect(36, 142, 258, 124, fill, line, rx=8, sw=1.8 if hl else 1.3)
    out += a.text(50, 164, "Counter 설계도", size=13.5, weight="700", color=C["purple"][0])
    out += a.text(50, 188, "인스턴스 필드: count", size=12.5, mono=True)
    out += a.text(50, 210, "메서드: inc(), report()", size=12.5, mono=True)
    out += a.text(50, 234, "static 칸은 → Class 객체에", size=12, color=SUB)
    out += a.text(50, 256, "(코드·배치 정보만, 값은 없음)", size=11, color=MUTED)
    return out
a.add(klass(hl=True), show=[2])
a.add(klass(), show=[3, 4, 5, 6, 7, 8])

# Class 객체 (힙)
def mirror(val, hl=False, color="purple", note=None):
    line, fill = C["yellow"] if hl else C[color]
    out = a.rect(342, 142, 420, 86, fill, line, rx=8, sw=1.8 if hl else 1.4)
    out += a.text(356, 162, "Counter.class 객체 (java.lang.Class)", size=12, weight="700", color=line)
    out += a.rect(356, 172, 230, 44, "#FFFFFF", C["gray"][0], rx=4, sw=1.1)
    out += a.text(370, 200, f"static total = {val}", size=15, mono=True, weight="700")
    if note:
        out += a.text(600, 192, note[0], size=11.5, color=SUB)
        out += a.text(600, 210, note[1], size=11.5, color=SUB)
    return out
a.add(mirror(0, hl=True, note=("준비 단계:", "일단 0으로")), show=[2])
a.add(mirror(100, hl=True, note=("초기화:", "딱 한 번 실행")), show=[3])
a.add(mirror(100, note=("클래스에 하나", "")), show=[4, 5])
a.add(mirror(101, hl=True, note=("모두가 함께", "쓰는 칸")), show=[6])
a.add(mirror(101, hl=True, note=("report()가", "읽는 칸")), show=[7])
a.add(mirror(101, color="green", note=("클래스가 살아", "있는 한 그대로")), show=[8])
# 설계도 ↔ Class 객체 연결
a.add(a.path_arrow("M 294 186 C 316 186, 318 184, 340 184", "purple", sw=1.6, dash="5 4"), show=[2, 3, 4, 5, 6, 7, 8])

# 인스턴스
def inst(x, title, cnt, hl=False, gray=False):
    line, fill = C["yellow"] if hl else (C["gray"] if gray else C["orange"])
    out = a.rect(x, 262, 200, 96, fill, line, rx=8, sw=1.8 if hl else 1.4)
    out += a.text(x + 12, 282, title, size=12, weight="700", color=line)
    out += a.rect(x + 10, 290, 180, 18, "#FFFFFF", C["gray"][0], rx=3, sw=1)
    out += a.text(x + 18, 303, "머리말 → Counter 설계도", size=10.5, color=SUB)
    out += a.rect(x + 10, 314, 180, 34, "#FFFFFF", C["gray"][0], rx=3, sw=1)
    out += a.text(x + 100, 337, f"count = {cnt}", size=14.5, mono=True, weight="700", anchor="middle")
    return out
X1, X2 = 342, 562
a.add(inst(X1, "객체 ①", 0, hl=True), show=[4])
a.add(inst(X1, "객체 ①", 0), show=[5])
a.add(inst(X1, "객체 ①", 1, hl=True), show=[6])
a.add(inst(X1, "객체 ①", 1), show=[7])
a.add(inst(X1, "객체 ①", 1, gray=True), show=[8])
a.add(inst(X2, "객체 ②", 0, hl=True), show=[5])
a.add(inst(X2, "객체 ②", 0), show=[6, 7])
a.add(inst(X2, "객체 ②", 0, gray=True), show=[8])
a.add(a.text(553, 384, "아무도 안 가리킴 → GC 대상", size=12, weight="700", color=C["red"][0], anchor="middle"), show=[8])

# 스택 변수
def var(y, name, hl=False, null=False):
    out = a.box(34, y, 262, 34, "yellow" if hl else "blue", "", size=12)
    out += a.text(48, y + 22, f"Counter {name}", size=13, mono=True, weight="700")
    if null:
        out += a.text(262, y + 22, "null", size=13, mono=True, color=MUTED, anchor="end")
    else:
        out += a.text(270, y + 23, "●", size=15, color=C["blue"][0], anchor="middle")
    return out
def ptr(y, tx, ty):
    return a.path_arrow(f"M 282 {y + 17} C 320 {y + 17}, {tx - 30} {ty + 40}, {tx} {ty}", "blue", sw=1.7)
YA, YB = 324, 370
a.add(var(YA, "a", hl=True) + ptr(YA, X1 + 60, 360), show=[4])
a.add(var(YA, "a") + ptr(YA, X1 + 60, 360), show=[5, 7])
a.add(var(YA, "a", hl=True) + ptr(YA, X1 + 60, 360), show=[6])
a.add(var(YA, "a", null=True), show=[8])
a.add(var(YB, "b", hl=True) + ptr(YB, X2 + 60, 360), show=[5])
a.add(var(YB, "b") + ptr(YB, X2 + 60, 360), show=[6, 7])
a.add(var(YB, "b", null=True), show=[8])
a.add(a.text(48, 345, "int t = 100", size=13, mono=True, color=SUB), show=[3])

# ⑥ 화살표: inc가 두 칸을 올림
a.add(a.badge(400, 420, "a.count +1 (객체 ①만)", "yellow") + a.badge(620, 420, "total +1 (공유)", "yellow"), show=[6])
# ⑦ static 메서드
a.add(a.badge(470, 420, "report(): this 없음 → count는 못 봄, total만", "purple"), show=[7])
a.add(a.path_arrow("M 294 210 C 330 210, 330 205, 356 200", "purple", sw=1.9), show=[7])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("04-05_static-vs-instance.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
