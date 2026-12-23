"""07-11 래퍼 클래스와 오토박싱 — Integer.valueOf의 캐시(-128~127), 캐시 밖의 새 객체, 언박싱과 NPE"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
a = Anim(W, H, "오토박싱과 Integer 캐시", "같은 값이어도 캐시 안이면 같은 객체, 캐시 밖이면 매번 새 객체예요",
         "Integer a = 127은 javac가 Integer.valueOf(127)로 바꿔요. 127은 미리 만들어 둔 캐시(-128~127, 256개) 안이라 캐시의 객체를 받아요. "
         "b = 127도 같은 캐시 객체를 받아 a == b는 true예요. c = 128은 캐시 밖이라 new Integer(128)로 새 객체를 만들고, "
         "d = 128도 또 새 객체를 만들어 c == d는 false, 값을 비교하는 c.equals(d)는 true예요. "
         "int x = c는 c.intValue()로 값 128을 꺼내 스택 칸에 복사해요. "
         "Integer n = null에서 int y = n은 n.intValue()를 부르니 NullPointerException이 나요. "
         "JVM을 -XX:AutoBoxCacheMax=1000으로 띄우면 캐시가 1000까지 커져서 128도 캐시 객체가 되고 c == d가 true가 돼요.",
         scenes=[(3.0, "① Integer a = 127 → javac가 Integer.valueOf(127)로 → 캐시(-128~127) 안의 객체"),
                 (2.8, "② Integer b = 127 → 같은 캐시 객체 → a == b 는 true"),
                 (3.0, "③ Integer c = 128 → 캐시 밖 → new Integer(128) 새 객체"),
                 (3.2, "④ Integer d = 128 → 또 새 객체 → c == d 는 false, c.equals(d) 는 true"),
                 (3.0, "⑤ int x = c → c.intValue()로 값 128을 꺼내 칸에 복사 (언박싱)"),
                 (3.2, "⑥ Integer n = null; int y = n → n.intValue() → NullPointerException"),
                 (3.4, "⑦ -XX:AutoBoxCacheMax=1000으로 띄우면 128도 캐시 안 → c == d 가 true로 바뀌어요")])

# ── 코드 ─────────────────────────────────────────────────────────────
a.static(a.rect(20, 96, 362, 212, "#FFFFFF", C["gray"][0], rx=10, sw=1.2) +
         a.text(34, 118, "코드", size=12, weight="700", color=SUB))
CODE = ["Integer a = 127;", "Integer b = 127;", "Integer c = 128;", "Integer d = 128;",
        "a == b ?   c == d ?", "int x = c;", "Integer n = null; int y = n;"]
LY0, LDY = 142, 24
def ly(i): return LY0 + i * LDY
HL = {1: [0], 2: [1, 4], 3: [2], 4: [3, 4], 5: [5], 6: [6], 7: [2, 3, 4]}
for sc, lines in HL.items():
    for li in lines:
        col = "red" if sc == 6 else "yellow"
        a.add(a.rect(28, ly(li) - 16, 346, 22, C[col][1], C[col][0], rx=5, sw=1.1), show=[sc])
for i, line in enumerate(CODE):
    a.top(a.text(36, ly(i), line, size=12, mono=True, weight="700"))
a.add(a.text(368, ly(0), "Integer.valueOf(127)", size=10.5, mono=True, color=C["purple"][0], anchor="end"), show=[1])
a.add(a.text(368, ly(4), "true", size=11, weight="700", color=C["green"][0], anchor="end"), show=[2])
a.add(a.text(368, ly(4), "true / false", size=11, weight="700", color=C["red"][0], anchor="end"), show=[4, 5, 6])
a.add(a.text(368, ly(4), "true / true", size=11, weight="700", color=C["green"][0], anchor="end"), show=[7])
a.add(a.text(368, ly(5), "c.intValue()", size=10.5, mono=True, color=C["purple"][0], anchor="end"), show=[5])
a.add(a.text(368, ly(6) + 0, "n.intValue() 💥", size=10.5, mono=True, color=C["red"][0], anchor="end"), show=[6])

# ── 스택 ─────────────────────────────────────────────────────────────
a.static(a.rect(20, 318, 362, 184, C["blue"][1], C["blue"][0], rx=10, sw=1.3) +
         a.text(34, 340, "🟦 스택 (지역 변수)", size=12, weight="700", color=C["blue"][0]))
VX, VW, VH = 36, 140, 21
NAMES = ["a", "b", "c", "d", "x", "n"]
def vy(i): return 350 + i * 25
def var(i, val="●", color="blue"):
    y = vy(i)
    return (a.rect(VX, y, VW, VH, "#FFFFFF", C[color][0], rx=6, sw=1.3) +
            a.text(VX + 12, y + 15, NAMES[i], size=12, mono=True, weight="700") +
            a.text(VX + VW - 10, y + 15, val, size=11.5, mono=True, weight="700", anchor="end", color=C[color][0]))
a.add(var(0), show=[1, 2, 3, 4, 5, 6, 7])
a.add(var(1), show=[2, 3, 4, 5, 6, 7])
a.add(var(2), show=[3, 4, 5, 6, 7])
a.add(var(3), show=[4, 5, 6, 7])
a.add(var(4, "128 (값)", "green"), show=[5, 6])
a.add(var(5, "null", "gray"), show=[6])


# ── 힙 ───────────────────────────────────────────────────────────────
a.static(a.rect(410, 96, 370, 406, C["orange"][1], C["orange"][0], rx=10, sw=1.3) +
         a.text(422, 118, "🟧 힙", size=12, weight="700", color=C["orange"][0]))
# 캐시 상자
CX, CY, CW, CH = 424, 128, 342, 112
a.static(a.rect(CX, CY, CW, CH, "#FFFFFF", C["green"][0], rx=9, sw=1.5, dash="6 4"))
a.add(a.text(CX + 12, CY + 20, "Integer 캐시 — 미리 만든 256개", size=11.5, weight="700", color=C["green"][0]) +
      a.text(CX + 12, CY + 37, "범위 -128 ~ 127 (CDS 아카이브에서 로드)", size=10.5, color=SUB), show=[1, 2, 3, 4, 5, 6])
a.add(a.text(CX + 12, CY + 20, "Integer 캐시 — -XX:AutoBoxCacheMax=1000", size=11.5, weight="700", color=C["green"][0]) +
      a.text(CX + 12, CY + 37, "범위 -128 ~ 1000", size=10.5, color=SUB), show=[7])

def cells(labels, hl=None):
    out, x = "", CX + 12
    for lab in labels:
        w = 44
        on = hl is not None and lab in hl
        out += a.rect(x, CY + 54, w - 4, 40, C["yellow"][1] if on else "#FFFFFF",
                      C["yellow"][0] if on else C["orange"][0], rx=5, sw=1.6 if on else 1.1)
        out += a.text(x + (w - 4) / 2, CY + 79, lab, size=11, mono=True, weight="700" if on else None,
                      anchor="middle", color=TEXT if lab != "…" else MUTED)
        x += w
    return out
a.add(cells(["-128", "-127", "…", "0", "…", "126", "127"]), show=[3, 4, 5, 6])
a.add(cells(["-128", "-127", "…", "0", "…", "126", "127"], hl={"127"}), show=[1, 2])
a.add(cells(["-128", "…", "127", "128", "…", "999", "1000"], hl={"128"}), show=[7])

# 캐시 밖 새 객체
def obj(x, y, label, sub, color="orange"):
    return (a.rect(x, y, 170, 42, "#FFFFFF", C[color][0], rx=8, sw=1.5) +
            a.text(x + 12, y + 18, label, size=12, mono=True, weight="700") +
            a.text(x + 12, y + 34, sub, size=10.5, color=SUB))
N1X, N1Y, N2Y = 440, 270, 330
a.add(obj(N1X, N1Y, "Integer(128)", "c가 만든 새 객체"), show=[3, 4, 5, 6])
a.add(a.badge(N1X + 116, N1Y - 8, "새 객체", "yellow", size=12), show=[3])
a.add(obj(N1X, N2Y, "Integer(128)", "d가 만든 또 다른 객체"), show=[4, 5, 6])
a.add(a.badge(N1X + 116, N2Y - 8, "새 객체", "yellow", size=12), show=[4])
a.add(a.text(N1X + 180, N1Y + 50, "== → false", size=11.5, weight="700", color=C["red"][0]) +
      a.text(N1X + 180, N1Y + 68, "equals → true", size=11.5, weight="700", color=C["green"][0]), show=[4])
a.add(a.path_arrow(f"M {N1X + 170} {N1Y + 30} C {N1X + 250} {N1Y + 90}, {N1X + 200} {vy(4) + 10}, {VX + VW + 4} {vy(4) + 10}", "green", sw=1.4, dash="4 3") +
      a.text(N1X + 60, vy(4) + 2, "intValue() → 값 128 복사", size=11, color=C["green"][0], weight="700"), show=[5])

# NPE
a.add(a.rect(424, 412, 342, 64, C["red"][1], C["red"][0], rx=8, sw=1.6) +
      a.text(436, 434, "NullPointerException", size=12.5, mono=True, weight="700", color=C["red"][0]) +
      a.text(436, 452, "Cannot invoke \"Integer.intValue()\"", size=10.5, mono=True, color=SUB) +
      a.text(436, 467, "because \"<local1>\" is null", size=10.5, mono=True, color=SUB), show=[6])

# 화살표 (패널 사이 통로로)
def ref(i, lane, tx, ty, color="blue"):
    y0 = vy(i) + VH / 2
    return a.path_arrow(f"M {VX + VW + 2} {y0} L {lane} {y0} L {lane} {ty} L {tx} {ty}", color, sw=1.5)
a.add(ref(0, 388, CX - 2, CY + 62), show=[1, 2, 3, 4, 5, 6, 7])
a.add(ref(1, 394, CX - 2, CY + 74), show=[2, 3, 4, 5, 6, 7])
a.add(ref(2, 400, N1X - 2, N1Y + 21), show=[3, 4, 5, 6])
a.add(ref(3, 406, N1X - 2, N2Y + 21), show=[4, 5, 6])
a.add(ref(2, 400, CX - 2, CY + 86, "green"), show=[7])
a.add(ref(3, 406, CX - 2, CY + 98, "green"), show=[7])
a.add(a.text(CX + 12, CY + CH + 18, "a·b → 127 객체 하나", size=11, color=C["blue"][0], weight="700"), show=[2])
a.add(a.text(CX + 12, CY + CH + 18, "a·b → 127,  c·d → 128 객체 하나", size=11, color=C["green"][0], weight="700"), show=[7])
a.add(a.text(CX + 12, 440, "이 옵션은 Integer에만 들어요", size=12, color=SUB, weight="700")
      + a.text(CX + 12, 460, "Long·Short는 늘 -128~127, Byte는 전부,", size=12, color=SUB)
      + a.text(CX + 12, 478, "Character는 0~127만 캐시해요", size=12, color=SUB), show=[7])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("07-11_boxing-cache.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
