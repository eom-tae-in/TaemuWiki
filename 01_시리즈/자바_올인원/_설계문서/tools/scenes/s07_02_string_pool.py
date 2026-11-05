"""07-02 String Pool과 intern — 리터럴은 풀에서 하나를 같이 쓰고, new는 풀 밖에 새 객체를 만들고, intern()은 풀의 대표를 돌려줘요"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
a = Anim(W, H, "문자열 풀과 intern", "같은 내용의 리터럴은 풀의 객체 하나를 같이 쓰고, new String은 풀 밖에 새 객체를 만들어요",
         "String a = \"java\"를 실행하면 JVM이 문자열 풀(StringTable)에서 내용이 java인 객체를 찾고(없으면 만들어 등록하고) a가 그 대표 객체를 가리켜요. "
         "b = \"java\"는 풀에 이미 있으니 같은 객체를 받아 a == b가 true예요. "
         "c = new String(\"java\")는 풀 밖에 새 String 객체를 만들어요. 내용 배열(byte[])은 불변이라 풀의 객체와 같이 써요. "
         "a == c는 다른 객체라 false, 내용을 비교하는 a.equals(c)는 true예요. "
         "d = c.intern()은 풀에서 내용이 같은 객체를 찾아 그 대표를 돌려주니 a == d는 true예요. "
         "풀에 없던 내용 kotlin을 실행 중에 만들고 intern하면, 그 객체 자신이 풀에 등록돼요(JDK 7부터). "
         "풀은 JDK 7부터 일반 힙 안에 있어서, 아무도 가리키지 않는 풀 문자열은 GC가 치우고 풀의 항목도 지워요.",
         scenes=[(3.0, "① a = \"java\" — 풀에서 \"java\"를 찾아(없으면 만들어 등록) 그 대표를 a가 가리켜요"),
                 (2.8, "② b = \"java\" — 풀에 이미 있어요 → 같은 객체를 받아요 (a == b → true)"),
                 (3.2, "③ c = new String(\"java\") — 풀 밖에 새 객체. 내용 배열(byte[])은 같이 써요"),
                 (3.0, "④ a == c → false (다른 객체) · a.equals(c) → true (내용이 같음)"),
                 (3.0, "⑤ d = c.intern() — 풀에서 내용이 같은 대표를 찾아 돌려줘요 (a == d → true)"),
                 (3.2, "⑥ 실행 중에 만든 \"kotlin\"을 intern() — 풀에 없던 내용이면 그 객체 자신이 등록돼요"),
                 (3.2, "⑦ e = null — 아무도 안 가리키는 풀 문자열은 GC가 치우고 풀 항목도 지워요 (풀은 힙 안)")])

# ── 코드 패널 ───────────────────────────────────────────────────────
a.static(a.rect(20, 96, 362, 214, "#FFFFFF", C["gray"][0], rx=10, sw=1.2) +
         a.text(34, 118, "코드", size=12, weight="700", color=SUB))
CODE = ['String a = "java";',
        'String b = "java";',
        'String c = new String("java");',
        'a == c  /  a.equals(c)',
        'String d = c.intern();',
        'String e = sb.toString().intern();',
        'e = null;  … GC',
        ]
LY0, LDY = 144, 24
def ly(i):
    return LY0 + i * LDY
HL = {1: [0], 2: [1], 3: [2], 4: [3], 5: [4], 6: [5], 7: [6]}
for sc, lines in HL.items():
    for li in lines:
        a.add(a.rect(28, ly(li) - 16, 346, 22, C["yellow"][1], C["yellow"][0], rx=5, sw=1.1), show=[sc])
for i, line in enumerate(CODE):
    a.top(a.text(36, ly(i), line, size=12, mono=True, weight="700"))
# 결과 표시
a.add(a.text(368, ly(1), "a == b → true", size=11, color=C["green"][0], weight="700", anchor="end"), show=[2])
a.add(a.text(368, ly(3), "false / true", size=11, color=C["red"][0], weight="700", anchor="end"), show=[4])
a.add(a.text(368, ly(4), "a == d → true", size=11, color=C["green"][0], weight="700", anchor="end"), show=[5])

# ── 스택(변수) 패널 ─────────────────────────────────────────────────
a.static(a.rect(20, 320, 362, 180, C["blue"][1], C["blue"][0], rx=10, sw=1.3) +
         a.text(34, 342, "🟦 스택 (지역 변수)", size=12, weight="700", color=C["blue"][0]))
VX, VW, VH = 36, 140, 24
VARS = ["a", "b", "c", "d", "e"]
def vy(i):
    return 354 + i * 28
def var(i, val="●", color="blue"):
    y = vy(i)
    return (a.rect(VX, y, VW, VH, "#FFFFFF", C[color][0], rx=6, sw=1.3) +
            a.text(VX + 12, y + 17, VARS[i], size=12.5, mono=True, weight="700") +
            a.text(VX + VW - 12, y + 17, val, size=12, mono=True, weight="700", anchor="end", color=C[color][0]))
a.add(var(0), show=[1, 2, 3, 4, 5, 6, 7])
a.add(var(1), show=[2, 3, 4, 5, 6, 7])
a.add(var(2), show=[3, 4, 5, 6, 7])
a.add(var(3), show=[5, 6, 7])
a.add(var(4), show=[6])
a.add(var(4, "null", "gray"), show=[7])

# ── 힙 패널 ─────────────────────────────────────────────────────────
a.static(a.rect(410, 96, 370, 404, C["orange"][1], C["orange"][0], rx=10, sw=1.3) +
         a.text(422, 118, "🟧 힙", size=12, weight="700", color=C["orange"][0]))
# 문자열 풀 영역
a.static(a.rect(424, 130, 340, 168, "#FFFFFF", C["green"][0], rx=9, sw=1.5, dash="6 4") +
         a.text(436, 150, "문자열 풀 (StringTable: 내용 → 대표 객체)", size=11.5, weight="700", color=C["green"][0]))

def sobj(x, y, title, sub, color="orange", dash=None):
    return (a.rect(x, y, 180, 46, "#FFFFFF", C[color][0], rx=8, sw=1.6, dash=dash) +
            a.text(x + 12, y + 20, title, size=12.5, mono=True, weight="700",
                   color=MUTED if color == "gray" else TEXT) +
            a.text(x + 12, y + 37, sub, size=10.5, color=MUTED if color == "gray" else SUB))

PX, PY = 440, 164      # 풀의 "java"
KX, KY = 440, 232      # 풀의 "kotlin"
NX, NY = 440, 330      # new String
a.add(sobj(PX, PY, 'String "java"', "풀의 대표 객체"), show=[1, 2, 3, 4, 5, 6, 7])
a.add(a.badge(PX + 128, PY - 8, "대표 객체", "yellow", size=10.5), show=[1])
a.add(sobj(NX, NY, 'String "java"', "new로 만든 별개 객체"), show=[3, 4, 5, 6, 7])
a.add(a.badge(NX + 128, NY - 8, "새 객체", "yellow", size=10.5), show=[3])
a.add(sobj(KX, KY, 'String "kotlin"', "실행 중 생성 → intern으로 등록"), show=[6])
a.add(sobj(KX, KY, 'String "kotlin"', "아무도 안 씀 → GC가 치움", "gray", dash="5 4"), show=[7])
a.add(a.text(KX + 172, KY + 28, "✗", size=18, weight="700", color=C["red"][0], anchor="end"), show=[7])

# 공유되는 byte[]
BX, BY = 646, 320
a.add(a.rect(BX, BY, 112, 46, "#FFFFFF", C["orange"][0], rx=8, sw=1.4) +
      a.text(BX + 10, BY + 19, "byte[]", size=11.5, mono=True, weight="700") +
      a.text(BX + 10, BY + 37, "j a v a", size=12, mono=True, color=SUB), show=[1, 2, 3, 4, 5, 6, 7])
a.add(a.path_arrow(f"M {PX + 180} {PY + 23} C {PX + 240} {PY + 30}, {BX + 50} {BY - 40}, {BX + 50} {BY}", "orange", sw=1.4),
      show=[1, 2, 3, 4, 5, 6, 7])
a.add(a.arrow(NX + 180, NY + 23, BX - 2, BY + 23, "orange", sw=1.4), show=[3, 4, 5, 6, 7])
a.add(a.text(BX + 56, BY + 64, "불변이라 같이 써요", size=10.5, color=C["orange"][0], weight="700", anchor="middle"), show=[3])

# 변수 → 객체 화살표
def ref(i, lane, tx, ty, color="blue", dash=None):
    """변수 → 패널 사이 통로(lane)로 올라가서 → 객체 왼쪽으로"""
    y0 = vy(i) + VH / 2
    return a.path_arrow(f"M {VX + VW + 2} {y0} L {lane} {y0} L {lane} {ty} L {tx} {ty}", color, sw=1.6, dash=dash)
a.add(ref(0, 386, PX - 2, PY + 12), show=[1, 2, 3, 4, 5, 6, 7])
a.add(ref(1, 392, PX - 2, PY + 24), show=[2, 3, 4, 5, 6, 7])
a.add(a.arrow(VX + VW + 2, vy(2) + VH / 2, NX - 2, NY + 23, "blue", sw=1.6), show=[3, 4, 5, 6, 7])
a.add(ref(3, 398, PX - 2, PY + 36, "green"), show=[5, 6, 7])
a.add(ref(4, 404, KX - 2, KY + 23, "green"), show=[6])

# 비교 장면 강조
a.add(a.rect(PX - 6, PY - 6, 192, 58, "none", C["red"][0], rx=10, sw=2, dash="5 4") +
      a.rect(NX - 6, NY - 6, 192, 58, "none", C["red"][0], rx=10, sw=2, dash="5 4") +
      a.text(PX, NY - 14, "== : 같은 객체인가? → 아니요", size=11.5, color=C["red"][0], weight="700"), show=[4])
a.add(a.text(PX, NY + 66, "equals : 내용이 같은가? → 예", size=11.5, color=C["green"][0], weight="700"), show=[4])
a.add(a.path_arrow(f"M {NX + 90} {NY} C {NX + 90} {NY - 40}, {PX + 200} {PY + 80}, {PX + 150} {PY + 46}", "green", sw=1.6, dash="5 4") +
      a.text(NX + 100, NY - 9, "intern(): 풀에서 대표 찾기", size=11, color=C["green"][0], weight="700"), show=[5])

# 하단 메모
a.add(a.text(426, 424, "같은 내용의 리터럴은 클래스가 달라도 이 객체 하나예요", size=11, color=SUB), show=[1, 2])
a.add(a.text(426, 424, "new는 \"항상\" 풀 밖에 새 객체 (인자 \"java\"는 풀의 리터럴)", size=11, color=SUB), show=[3])
a.add(a.text(426, 424, "풀에 없던 내용이면 복사하지 않고 그 객체를 등록해요 (JDK 7+)", size=11, color=SUB), show=[6])
a.add(a.text(426, 424, "풀은 JDK 7부터 힙 안에 있어요 (그 전엔 PermGen)", size=11, color=SUB), show=[7])
a.add(a.text(426, 444, "→ 쓰지 않는 풀 문자열도 일반 객체처럼 GC 대상", size=11, color=SUB), show=[7])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("07-02_string-pool.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
