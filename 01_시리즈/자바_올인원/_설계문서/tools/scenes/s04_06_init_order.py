"""04-06 (🏆) 객체 초기화 순서 — 부모 static → 자식 static → (할당·0) → 부모 인스턴스(필드·블록·생성자) → 자식 인스턴스"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 540
a = Anim(W, H, "new Child()의 실행 순서", "static은 클래스마다 한 번, 인스턴스는 부모 → 자식 (JDK 25)",
         "new Child()를 처음 하면 부모 Parent의 static 필드와 블록, 그다음 자식 Child의 static 필드와 블록이 실행돼요. "
         "이어서 힙에 Child 객체가 만들어지고 모든 필드가 null로 채워져요. Child 생성자는 첫 줄 super()로 Parent 생성자에 들어가, "
         "Parent의 인스턴스 필드와 블록, 생성자 본문을 실행해요. 돌아와서 Child의 인스턴스 필드와 블록, 생성자 본문이 실행돼요. "
         "두 번째 new Child()에서는 static 부분 없이 5번부터 10번만 실행돼요.",
         scenes=[(2.8, "① new Child() — Child를 처음 씀. 클래스 초기화는 부모부터!"),
                 (2.8, "② Parent 클래스 초기화: static 필드 → static 블록 (쓴 순서대로)"),
                 (2.8, "③ Child 클래스 초기화: static 필드 → static 블록"),
                 (2.8, "④ 힙에 Child 객체 할당 — 부모 몫 pf, 자식 몫 cf 모두 null로"),
                 (3.2, "⑤ Child() 첫 줄 super() → Parent 쪽: 인스턴스 필드 → 인스턴스 블록"),
                 (2.6, "⑥ 그다음 Parent 생성자 본문"),
                 (3.0, "⑦ Child로 돌아와서: 인스턴스 필드 → 인스턴스 블록"),
                 (3.4, "⑧ 마지막으로 Child 생성자 본문. 두 번째 new Child()는 ⑤~⑧만!")])

# 코드 패널
a.static(a.rect(20, 58, 392, 432, "#FFFFFF", C["gray"][0], rx=10, sw=1.2) +
         a.text(34, 80, "소스 코드", size=12, weight="700", color=MUTED))
LINES = [
    ("class Parent {", None),
    ('  static String ps = log("1");', "P_S"),
    ('  static { log("2"); }', "P_S"),
    ('  String pf = log("5");', "P_I"),
    ('  { log("6"); }', "P_I"),
    ('  Parent() { log("7"); }', "P_C"),
    ("}", None),
    ("class Child extends Parent {", None),
    ('  static String cs = log("3");', "C_S"),
    ('  static { log("4"); }', "C_S"),
    ('  String cf = log("8");', "C_I"),
    ('  { log("9"); }', "C_I"),
    ('  Child() { super(); log("10"); }', "C_C"),
    ("}", None),
]
Y0, LH = 108, 26
HL = {2: [1, 2], 3: [8, 9], 5: [12, 3, 4], 6: [5], 7: [10, 11], 8: [12]}
for sc, idxs in HL.items():
    for i in idxs:
        col = "yellow"
        a.add(a.rect(28, Y0 + i * LH - 17, 376, 23, C[col][1], C[col][0], rx=4, sw=1.1), show=[sc])
for i, (line, kind) in enumerate(LINES):
    color = C["purple"][0] if kind and kind.endswith("_S") else (C["orange"][0] if kind and kind.endswith("_I") else (C["green"][0] if kind and kind.endswith("_C") else TEXT))
    a.top(a.text(38, Y0 + i * LH, line, size=13, mono=True, color=color, weight="700" if kind is None else None))
# 범례
a.static(a.text(34, 476, "■ static(클래스 한 번)", size=11.5, color=C["purple"][0]) +
         a.text(178, 476, "■ 인스턴스 필드·블록", size=11.5, color=C["orange"][0]) +
         a.text(318, 476, "■ 생성자", size=11.5, color=C["green"][0]))
# ① 화살표: Child → Parent 먼저
a.add(a.path_arrow(f"M 300 {Y0 + 7 * LH - 6} C 380 {Y0 + 7 * LH - 40}, 380 {Y0 - 10}, 200 {Y0 - 6}", "red", sw=2) +
      a.badge(300, Y0 + 7 * LH - 34, "부모 먼저", "red"), show=[1])
# ⑤ super() 화살표
a.add(a.path_arrow(f"M 250 {Y0 + 12 * LH - 18} C 420 {Y0 + 12 * LH - 60}, 420 {Y0 + 3 * LH + 20}, 404 {Y0 + 3 * LH}", "blue", sw=1.8, dash="5 4") +
      a.text(330, Y0 + 9 * LH + 10, "super()", size=12, mono=True, weight="700", color=C["blue"][0]), show=[5])

# 출력 패널
a.static(a.rect(428, 58, 352, 276, "#FFFFFF", C["gray"][0], rx=10, sw=1.2) +
         a.text(442, 80, "출력 (실행된 순서)", size=12, weight="700", color=MUTED))
OUT = ["1. Parent static 필드", "2. Parent static 블록", "3. Child static 필드", "4. Child static 블록",
       "5. Parent 인스턴스 필드", "6. Parent 인스턴스 블록", "7. Parent 생성자 본문",
       "8. Child 인스턴스 필드", "9. Child 인스턴스 블록", "10. Child 생성자 본문"]
UPTO = {1: 0, 2: 2, 3: 4, 4: 4, 5: 6, 6: 7, 7: 9, 8: 10}
for sc, n in UPTO.items():
    for k in range(n):
        new = k >= UPTO.get(sc - 1, 0)
        col = C["purple"][0] if k < 4 else (C["green"][0] if k in (6, 9) else C["orange"][0])
        a.add(a.text(446, 104 + k * 24, ("▶ " if new else "  ") + OUT[k], size=13, mono=False,
                     weight="700" if new else None, color=col if new else SUB), show=[sc])

# 객체 패널
a.static(a.rect(428, 344, 352, 146, C["orange"][1], C["orange"][0], rx=10, sw=1.3) +
         a.text(442, 364, "🟧 힙: Child 객체", size=12, weight="700", color=C["orange"][0]))
def obj(pf, cf, hl_pf=False, hl_cf=False):
    out = a.rect(444, 374, 320, 20, "#FFFFFF", C["gray"][0], rx=3, sw=1)
    out += a.text(454, 388, "머리말: 나는 Child", size=11, color=SUB)
    for i, (label, v, hl) in enumerate([("Parent 몫  pf", pf, hl_pf), ("Child 몫   cf", cf, hl_cf)]):
        y = 402 + i * 40
        fill, line = (C["yellow"][1], C["yellow"][0]) if hl else ("#FFFFFF", C["gray"][0])
        out += a.rect(444, y, 320, 34, fill, line, rx=4, sw=1.2)
        out += a.text(456, y + 22, f"{label} = {v}", size=13, mono=True, weight="700")
    return out
a.add(a.text(604, 430, "(아직 객체 없음)", size=12, color=MUTED, anchor="middle"), show=[1, 2, 3])
a.add(obj("null", "null", True, True), show=[4])
a.add(obj('"5"', "null", hl_pf=True), show=[5])
a.add(obj('"5"', "null"), show=[6])
a.add(obj('"5"', '"8"', hl_cf=True), show=[7])
a.add(obj('"5"', '"8"'), show=[8])
a.add(a.badge(662, 306, "다음 new → 5~10만", "green", size=11), show=[8])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("04-06_init-order.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
