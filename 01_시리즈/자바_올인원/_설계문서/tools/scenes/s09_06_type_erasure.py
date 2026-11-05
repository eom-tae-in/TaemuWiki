"""09-06 타입 소거 — 라벨 검사 → 라벨 떼기(소거) → checkcast 삽입 → 브리지 메서드 → 실행 중엔 클래스 하나(Signature만 남음) → 요약"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 540
NB = " "
a = Anim(W, H, "타입 소거", "라벨은 검사에만 쓰고, 출고할 때 떼어 내요",
         "소스의 List<String>에는 String이라는 라벨이 붙어 있어요. javac는 이 라벨로 names.add(42)를 컴파일 오류로 막아요. "
         "검사가 끝나면 라벨을 떼어 List<String>은 List가, T는 Object가 되어 클래스 파일에 들어가요. "
         "대신 값을 꺼내는 곳에는 checkcast String을 넣어 줘요. "
         "Animal이 Comparable<Animal>을 구현하면 소거된 인터페이스의 compareTo(Object)와 맞추려고 컴파일러가 브리지 메서드 compareTo(Object)를 만들어 compareTo((Animal) o)를 부르게 해요. "
         "실행 중에는 List<String>과 List<Integer> 객체가 같은 ArrayList 클래스 하나를 써서, 객체는 타입 인자를 몰라요. "
         "다만 필드·메서드·클래스 선언의 타입 인자는 Signature 속성으로 남아 리플렉션으로 읽을 수 있어요.",
         scenes=[(2.8, "① 소스에는 라벨이 붙어 있어요 — List<String>"),
                 (2.8, "② javac가 라벨로 검사해요 — names.add(42)는 거부"),
                 (3.0, "③ 검사가 끝나면 라벨을 떼요 — List<String> → List, T → Object"),
                 (3.0, "④ 꺼내는 곳엔 캐스트를 넣어 줘요 — checkcast String"),
                 (3.2, "⑤ 소거된 시그니처와 맞추려고 브리지 메서드를 만들어요"),
                 (3.2, "⑥ 실행 중엔 클래스 하나 — 객체는 타입 인자를 몰라요"),
                 (3.8, "⑦ 라벨은 컴파일러의 검사용, 선언에만 기록이 남아요")])

# ── 상단 파이프라인 ──────────────────────────────────────────────────
STAGES = [(24, "① 소스 (.java)"), (290, "② javac: 검사 → 소거 → 캐스트·브리지"), (556, "③ 클래스 파일 · JVM")]
SW = 220
for i, (x, lab) in enumerate(STAGES):
    a.static(a.rect(x, 60, SW, 36, "#FFFFFF", "#D6D2C8", rx=8, sw=1.3) + a.text(x + SW / 2, 83, lab, size=12, weight="700", anchor="middle", color=SUB))
    if i < 2:
        a.static(a.arrow(x + SW + 6, 78, STAGES[i + 1][0] - 6, 78, color="gray"))
STAGE_OF = {1: 0, 2: 1, 3: 1, 4: 1, 5: 1, 6: 2}
for sc, st in STAGE_OF.items():
    x = STAGES[st][0]
    a.add(a.rect(x, 60, SW, 36, C["yellow"][1], C["yellow"][0], rx=8, sw=2) +
          a.text(x + SW / 2, 83, STAGES[st][1], size=12, weight="700", anchor="middle"), show=[sc])

def code_panel(x, y, w, h, title, lines, hl=None, color_lines=None):
    out = a.rect(x, y, w, h, "#FFFFFF", "#D6D2C8", rx=10)
    out += a.text(x + 14, y + 22, title, size=12, weight="700", color=SUB)
    for k, line in enumerate(lines):
        ly = y + 50 + k * 24
        if hl and k in hl:
            out += a.rect(x + 8, ly - 17, w - 16, 23, C["yellow"][1], C["yellow"][0], rx=5, sw=1)
        col = (color_lines or {}).get(k, TEXT)
        out += a.text(x + 16, ly, line.replace(" ", NB), size=12, mono=True, weight="700", color=col)
    return out

LP = (24, 112, 368, 220)    # 왼쪽 코드
RP = (408, 112, 368, 220)   # 오른쪽 결과

SRC = ['List<String> names = new ArrayList<>();', 'names.add("자바");', 'String s = names.get(0);']
# ①②
a.add(code_panel(*LP, "소스 코드", SRC), show=[1])
a.add(code_panel(*LP, "소스 코드", SRC + ['names.add(42);'], hl=[3], color_lines={3: C["red"][0]}), show=[2])

# 오른쪽: 리스트 객체 + 라벨
obj = a.rect(470, 170, 230, 70, C["orange"][1], C["orange"][0], rx=10, sw=1.5)
obj += a.text(485, 194, "List 상자", size=12.5, weight="700", color=C["orange"][0])
obj += a.rect(485, 204, 70, 26, "#FFFFFF", C["orange"][0], rx=5, sw=1.1) + a.text(520, 222, "\"자바\"", size=11.5, mono=True, anchor="middle")
a.add(a.rect(*RP, "#FFFFFF", "#D6D2C8", rx=10) + a.text(RP[0] + 14, RP[1] + 22, "컴파일러가 보는 것", size=12, weight="700", color=SUB) + obj, show=[1, 2, 3])
tag = a.rect(600, 142, 92, 28, C["yellow"][1], C["yellow"][0], rx=14, sw=1.5) + a.text(646, 161, "<String>", size=12, mono=True, weight="700", anchor="middle")
a.add(tag, show=[1, 2, 3], pos={1: (0, 0), 2: (0, 0), 3: (64, 112)})
a.add(a.text(RP[0] + 14, 270, "라벨 = 타입 인자. 이 상자엔 String만", size=12, color=SUB), show=[1])
a.add(a.rect(RP[0] + 12, 252, 344, 64, C["red"][1], C["red"][0], rx=8, sw=1.3) +
      a.text(RP[0] + 24, 276, "✗ int cannot be converted to String", size=11.5, mono=True, weight="700", color=C["red"][0]) +
      a.text(RP[0] + 24, 300, "라벨과 안 맞으면 컴파일 오류 — 실행 전에 막아요", size=11.5, color=SUB), show=[2])
a.add(a.text(RP[0] + 14, 268, "라벨을 떼면: List<String> → List", size=12.5, weight="700") +
      a.text(RP[0] + 14, 292, "Box<T>의 T → Object (바운드가 있으면 그 바운드)", size=11.5, color=SUB), show=[3])

# ③ 소거된 코드
ERASED = ['List names = new ArrayList();', 'names.add("자바");', 'String s = names.get(0);   // ?']
a.add(code_panel(*LP, "소거 후 (개념상)", ERASED, hl=[0]), show=[3])
# ④ 캐스트
CAST = ['List names = new ArrayList();', 'names.add("자바");', 'String s = (String) names.get(0);']
a.add(code_panel(*LP, "소거 후 + 캐스트 삽입", CAST, hl=[2]), show=[4])
a.add(code_panel(*RP, "바이트코드 (javap -c)", ['invokeinterface List.get', '   :(I)Ljava/lang/Object;', 'checkcast java/lang/String', 'astore_2'],
                 hl=[2], color_lines={0: C["purple"][0], 1: C["purple"][0], 3: C["purple"][0]}), show=[4])

# ⑤ 브리지
BR_SRC = ['class Animal', '    implements Comparable<Animal> {', '  public int compareTo(Animal o) {', '    return ...; }', '}']
a.add(code_panel(*LP, "소스: 내가 쓴 메서드", BR_SRC), show=[5])
BR_GEN = ['// 컴파일러가 추가 (ACC_BRIDGE, SYNTHETIC)', 'public int compareTo(Object o) {', '  return compareTo((Animal) o);', '}']
a.add(code_panel(*RP, "클래스 파일: 브리지 메서드", BR_GEN, hl=[1, 2], color_lines={0: MUTED}), show=[5])

# ⑥ 실행 중
rt = a.rect(24, 112, 752, 220, "#FFFFFF", "#D6D2C8", rx=10)
rt += a.text(38, 134, "실행 중 (JVM)", size=12, weight="700", color=SUB)
rt += a.rect(60, 152, 200, 54, C["orange"][1], C["orange"][0], rx=8, sw=1.5) + a.text(160, 176, "ArrayList 객체", size=12, mono=True, weight="700", anchor="middle") + a.text(160, 196, "(소스에선 List<String>)", size=10.5, anchor="middle", color=SUB)
rt += a.rect(60, 236, 200, 54, C["orange"][1], C["orange"][0], rx=8, sw=1.5) + a.text(160, 260, "ArrayList 객체", size=12, mono=True, weight="700", anchor="middle") + a.text(160, 280, "(소스에선 List<Integer>)", size=10.5, anchor="middle", color=SUB)
rt += a.rect(330, 190, 200, 60, C["purple"][1], C["purple"][0], rx=8, sw=1.5) + a.text(430, 216, "java.util.ArrayList", size=12, mono=True, weight="700", anchor="middle", color=C["purple"][0]) + a.text(430, 236, "클래스는 하나", size=11, anchor="middle", color=SUB)
rt += a.arrow(262, 179, 326, 210, color="gray") + a.arrow(262, 263, 326, 232, color="gray")
rt += a.rect(560, 152, 200, 138, C["purple"][1], C["purple"][0], rx=8, sw=1.2)
rt += a.text(572, 174, "Signature 속성", size=12, weight="700", color=C["purple"][0])
for k, line in enumerate(["필드 List<String> names", "메서드 반환 List<String>", "extends Box<String>"]):
    rt += a.text(572, 198 + k * 22, line, size=11, mono=True)
rt += a.text(572, 274, "→ 리플렉션으로 읽혀요", size=11, color=SUB)
rt += a.text(38, 318, "a.getClass() == b.getClass()  →  true", size=12.5, mono=True, weight="700")
a.add(rt, show=[6])
a.add(a.rect(24, 346, 752, 120, C["red"][1], C["red"][0], rx=10, sw=1.2) +
      a.text(40, 372, "객체가 타입 인자를 모르니 할 수 없는 것", size=12.5, weight="700", color=C["red"][0]) +
      a.text(40, 398, "o instanceof List<String>   ·   new T()   ·   new T[10]", size=12, mono=True) +
      a.text(40, 422, "print(List<String>)와 print(List<Integer>) 오버로딩 (소거하면 같은 print(List))", size=12, mono=True) +
      a.text(40, 446, "→ 09-07에서 우회법(타입 토큰)을 봐요", size=11.5, color=SUB), show=[6])

# ①~⑤ 아래 설명 띠
NOTES = {1: "타입 인자는 컴파일러에게 주는 정보예요. 상자에 붙은 라벨처럼요.",
         2: "검사는 전부 컴파일 시점. 실행 전에 잘못된 값을 막아요.",
         3: "검사를 마친 라벨은 클래스 파일에 들어가지 않아요(선언의 Signature만 예외).",
         4: "꺼낸 Object를 String으로 쓰는 곳에만 checkcast가 들어가요 — 손으로 쓴 캐스트와 같은 코드.",
         5: "Comparable의 compareTo는 소거하면 compareTo(Object). 그 이름으로 불려도 내 메서드로 연결되게."}
for sc, t in NOTES.items():
    a.add(a.rect(24, 350, 752, 50, "#FFFFFF", "#D6D2C8", rx=10) + a.text(40, 381, t, size=12, color=SUB), show=[sc])
a.add(a.text(40, 430, "raw 타입으로 compareTo(\"문자열\")을 부르면 브리지의 (Animal) 캐스트에서 ClassCastException", size=11.5, color=C["red"][0], weight="700"), show=[5])

# ⑦ 요약
sm = a.rect(24, 112, 752, 354, "#FFFFFF", C["green"][0], rx=10, sw=1.4)
sm += a.text(400, 146, "타입 소거 다섯 줄 요약", size=16, weight="700", anchor="middle")
RULES = [("1", "컴파일러가 타입 인자로 먼저 검사해요", "잘못 넣으면 컴파일 오류"),
         ("2", "타입 인자를 지워요", "List<String> → List, T → 첫 번째 바운드(없으면 Object)"),
         ("3", "꺼내 쓰는 곳에 캐스트를 넣어요", "checkcast — 손으로 쓴 것과 같은 바이트코드"),
         ("4", "시그니처를 맞추려 브리지 메서드를 만들어요", "compareTo(Object) → compareTo((Animal) o)"),
         ("5", "선언엔 Signature로 남고, 객체는 몰라요", "리플렉션 OK · instanceof List<String> ✗ · new T() ✗")]
for k, (n, head, sub) in enumerate(RULES):
    y = 172 + k * 56
    sm += f'<circle cx="62" cy="{y + 16}" r="14" fill="{C["green"][1]}" stroke="{C["green"][0]}" stroke-width="1.5"/>'
    sm += a.text(62, y + 21, n, size=13, weight="700", anchor="middle", color=C["green"][0])
    sm += a.text(90, y + 14, head, size=13, weight="700")
    sm += a.text(90, y + 34, sub, size=11.5, mono=True, color=SUB)
a.add(sm, show=[7])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("09-06_type-erasure.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
