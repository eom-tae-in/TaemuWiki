"""04-02 (🏆) 클래스와 객체 — 설계도(메서드 영역) → new(힙에 0으로 → 생성자) → 참조 변수, 공유, this, GC"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 520
a = Anim(W, H, "클래스와 객체", "붕어빵 틀은 하나, 붕어빵은 new 할 때마다 (⚙️ HotSpot, JDK 25)",
         "클래스 Point는 메서드 영역에 하나 있는 설계도예요. new Point(3, 4)는 힙에 24바이트 객체를 만들어 필드를 0으로 채운 뒤 "
         "생성자가 3과 4를 넣고, 그 위치를 변수 p에 돌려줘요. 같은 값으로 new를 한 번 더 하면 다른 객체가 생겨 p == q는 false예요. "
         "r = p는 위치만 복사해 같은 객체를 가리켜요. 메서드는 클래스에 하나이고 호출할 때 this로 객체를 받아요. 아무도 가리키지 않는 객체는 GC 대상이에요.",
         scenes=[(2.8, "① 설계도: 클래스 Point가 메서드 영역에 올라와요 (처음 쓸 때 한 번)"),
                 (2.8, "② new Point(3, 4) → 먼저 힙에 칸을 잡고 모든 필드를 0으로 채워요"),
                 (2.6, "③ 생성자가 실행돼 x = 3, y = 4를 넣어요"),
                 (2.8, "④ new가 돌려준 '위치'를 변수 p에 담아요 — p는 객체가 아니라 위치표"),
                 (3.0, "⑤ Point q = new Point(3, 4) → 값이 같아도 새 객체. p == q는 false"),
                 (2.8, "⑥ Point r = p → 객체는 그대로, 위치표만 하나 더. r == p는 true"),
                 (3.2, "⑦ p.distance() → 메서드 코드는 클래스에 하나. 부를 때 this = p가 가리키는 객체"),
                 (3.0, "⑧ p = null; r = null; → 1번 객체를 가리키는 위치표가 없어요 → GC가 치울 대상")])

# 코드 줄
a.static(a.rect(20, 58, 760, 40, "#FFFFFF", C["gray"][0], rx=8, sw=1.2))
CODE = {1: "class Point { int x; int y; … }", 2: "Point p = new Point(3, 4);   // 1) 칸 확보",
        3: "Point p = new Point(3, 4);   // 2) 생성자", 4: "Point p = new Point(3, 4);   // 3) 위치를 p에",
        5: "Point q = new Point(3, 4);", 6: "Point r = p;", 7: "double d = p.distance();   // 5.0",
        8: "p = null;  r = null;"}
for sc, code in CODE.items():
    a.add(a.text(36, 84, code, size=14, mono=True, weight="700"), show=[sc])

# 패널
a.static(a.rect(20, 110, 290, 170, C["purple"][1], C["purple"][0], rx=10, sw=1.3) +
         a.text(32, 130, "🟪 메서드 영역 (설계도)", size=12, weight="700", color=C["purple"][0]))
a.static(a.rect(20, 292, 290, 178, C["blue"][1], C["blue"][0], rx=10, sw=1.3) +
         a.text(32, 312, "🟦 스택 (main 프레임)", size=12, weight="700", color=C["blue"][0]))
a.static(a.rect(326, 110, 454, 360, C["orange"][1], C["orange"][0], rx=10, sw=1.3) +
         a.text(338, 130, "🟧 힙 (객체)", size=12, weight="700", color=C["orange"][0]))

# 설계도 카드
def card(hl=False, hl_method=False):
    line, fill = C["yellow"] if hl else ("#7048E8", "#FFFFFF")
    out = a.rect(36, 142, 258, 124, fill, line, rx=8, sw=1.8 if hl else 1.3)
    out += a.text(50, 164, "class Point", size=14, mono=True, weight="700", color=C["purple"][0])
    out += a.text(50, 188, "필드: int x, int y", size=12.5, mono=True)
    out += a.text(50, 210, "생성자: Point(int, int)", size=12.5, mono=True)
    if hl_method:
        out += a.rect(44, 218, 242, 24, C["yellow"][1], C["yellow"][0], rx=4, sw=1.2)
    out += a.text(50, 235, "메서드: distance()", size=12.5, mono=True, weight="700" if hl_method else None)
    out += a.text(50, 256, "→ 코드는 여기 하나뿐", size=11, color=MUTED)
    return out
a.add(card(hl=True), show=[1])
a.add(card(), show=[2, 3, 4, 5, 6, 8])
a.add(card(hl_method=True), show=[7])

# 객체
def obj(x, y, xv, yv, color="orange", title="Point 객체", note=None, hl=False):
    line, fill = C[color]
    if hl:
        line, fill = C["yellow"]
    out = a.rect(x, y, 210, 100, fill, line, rx=8, sw=1.8 if hl else 1.4)
    out += a.text(x + 12, y + 20, title, size=12, weight="700", color=line)
    out += a.rect(x + 10, y + 28, 190, 20, "#FFFFFF", C["gray"][0], rx=3, sw=1)
    out += a.text(x + 18, y + 42, "머리말: 나는 Point (12바이트)", size=10.5, color=SUB)
    out += a.rect(x + 10, y + 52, 92, 38, "#FFFFFF", C["gray"][0], rx=3, sw=1)
    out += a.rect(x + 108, y + 52, 92, 38, "#FFFFFF", C["gray"][0], rx=3, sw=1)
    out += a.text(x + 56, y + 77, f"x = {xv}", size=14, mono=True, weight="700", anchor="middle")
    out += a.text(x + 154, y + 77, f"y = {yv}", size=14, mono=True, weight="700", anchor="middle")
    if note:
        out += a.text(x + 220, y + 50, note, size=11, color=MUTED)
    return out

O1 = (360, 150)
O2 = (360, 316)
a.add(obj(*O1, 0, 0, hl=True, title="① Point 객체 · 24바이트"), show=[2])
a.add(obj(*O1, 3, 4, hl=True, title="① Point 객체 · 24바이트"), show=[3])
a.add(obj(*O1, 3, 4, title="① Point 객체"), show=[4, 5, 6, 7])
a.add(obj(*O1, 3, 4, color="gray", title="① Point 객체"), show=[8])
a.add(a.text(O1[0] + 220, O1[1] + 70, "아무도 안 가리킴", size=11.5, color=C["red"][0], weight="700") +
      a.text(O1[0] + 220, O1[1] + 88, "→ GC 대상", size=11.5, color=C["red"][0], weight="700"), show=[8])
a.add(obj(*O2, 3, 4, hl=True, title="② Point 객체"), show=[5])
a.add(obj(*O2, 3, 4, title="② Point 객체"), show=[6, 7, 8])
a.add(a.text(O1[0] + 220, O1[1] + 40, "모든 필드가 0으로", size=11.5, color=SUB) +
      a.text(O1[0] + 220, O1[1] + 58, "(기본값, 03-01)", size=11, color=MUTED), show=[2])
a.add(a.text(O1[0] + 220, O1[1] + 40, "this.x = 3;", size=12, mono=True, color=SUB) +
      a.text(O1[0] + 220, O1[1] + 58, "this.y = 4;", size=12, mono=True, color=SUB), show=[3])

# 스택 변수
def var(y, name, hl=False, null=False):
    col = "yellow" if hl else "blue"
    out = a.box(34, y, 262, 34, col, "", size=12)
    out += a.text(48, y + 22, f"Point {name}", size=13, mono=True, weight="700")
    if null:
        out += a.text(262, y + 22, "null", size=13, mono=True, color=MUTED, anchor="end")
    else:
        out += a.text(270, y + 23, "●", size=15, color=C["blue"][0], anchor="middle")
    return out

def ptr(y, tx, ty, color="blue"):
    return a.path_arrow(f"M 282 {y + 17} C 330 {y + 17}, {tx - 50} {ty}, {tx - 2} {ty}", color, sw=1.7)

YP, YQ, YR = 324, 370, 416
a.add(var(YP, "p", hl=True) + ptr(YP, O1[0], O1[1] + 50), show=[4])
a.add(var(YP, "p") + ptr(YP, O1[0], O1[1] + 50), show=[5, 6])
a.add(var(YP, "p", hl=True) + ptr(YP, O1[0], O1[1] + 50), show=[7])
a.add(var(YP, "p", null=True), show=[8])
a.add(var(YQ, "q", hl=True) + ptr(YQ, O2[0], O2[1] + 50), show=[5])
a.add(var(YQ, "q") + ptr(YQ, O2[0], O2[1] + 50), show=[6, 7, 8])
a.add(var(YR, "r", hl=True) + ptr(YR, O1[0], O1[1] + 70), show=[6])
a.add(var(YR, "r") + ptr(YR, O1[0], O1[1] + 70), show=[7])
a.add(var(YR, "r", null=True), show=[8])

a.add(a.badge(600, 430, "p == q → false", "red"), show=[5])
a.add(a.badge(600, 430, "r == p → true", "green"), show=[6])
# ⑦ this 화살표
a.add(a.path_arrow(f"M 286 230 C 330 230, 330 {O1[1] + 10}, {O1[0] - 2} {O1[1] + 14}", "purple", sw=1.8, dash="5 4") +
      a.text(280, 235, "this = ①", size=12, mono=True, weight="700", color=C["purple"][0], anchor="end") +
      a.text(O1[0] + 220, O1[1] + 40, "√(3² + 4²) = 5.0", size=12.5, mono=True, color=SUB, weight="700"), show=[7])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("04-02_class-object.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
