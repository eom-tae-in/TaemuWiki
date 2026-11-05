"""04-11 다형성 — 컴파일 때는 변수 타입, 실행 때는 객체의 클래스 포인터 → 메서드 표"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 540
a = Anim(W, H, "a.sound()는 누구의 sound()?", "컴파일 때는 변수 타입, 실행 때는 객체의 클래스 (⚙️ HotSpot, JDK 25)",
         "Animal a = new Dog()는 위치만 복사하고 객체는 Dog 그대로예요. 컴파일러는 변수 타입 Animal에 sound()가 있는지만 확인해 "
         "invokevirtual Animal.sound를 적어요. 실행할 때 JVM은 객체 머리말의 클래스 포인터를 따라 Dog의 설계도로 가서, 메서드 표의 sound 칸에 "
         "적힌 Dog.sound를 불러요. a가 Cat을 가리키면 같은 호출이 Cat.sound가 돼요. 변수 타입에 없는 fetch()는 객체가 Dog여도 컴파일 오류이고, "
         "다운캐스팅은 실행 중에 진짜 클래스를 검사해 틀리면 ClassCastException이에요. JIT은 한 지점에서 늘 같은 타입만 보면 표를 거치지 않고 바로 붙여 넣어요.",
         scenes=[(3.0, "① Animal a = new Dog(); → 업캐스팅: 위치만 복사, 객체는 Dog 그대로"),
                 (3.0, "② 컴파일러는 변수 타입 Animal만 봐요: sound() 있음 → invokevirtual Animal.sound"),
                 (2.8, "③ 실행: 객체 머리말의 클래스 포인터를 따라 Dog의 설계도로"),
                 (2.8, "④ Dog의 메서드 표 sound 칸 → Dog.sound() 실행 → \"멍멍\""),
                 (3.0, "⑤ a = new Cat(); 같은 a.sound() → Cat 설계도의 sound 칸 → \"야옹\""),
                 (3.0, "⑥ a.fetch()? 변수 타입 Animal에 없으니 컴파일 오류 — 객체가 Dog여도!"),
                 (3.2, "⑦ (Dog) a → checkcast가 실행 중 진짜 클래스를 확인: Cat이면 ClassCastException"),
                 (3.4, "⑧ JIT: 이 지점에서 늘 한두 타입만 보면 표 대신 바로 붙여 넣기(인라이닝)")])

a.static(a.rect(20, 58, 760, 40, "#FFFFFF", C["gray"][0], rx=8, sw=1.2))
CODE = {1: "Animal a = new Dog();", 2: "a.sound();      // 컴파일러: Animal에 sound()가 있나?",
        3: "a.sound();      // 실행: 객체를 따라가 보자", 4: "a.sound();      // → \"멍멍\"",
        5: "a = new Cat();  a.sound();      // → \"야옹\"", 6: "a.fetch();      // ❌ cannot find symbol",
        7: "Dog d = (Dog) a;      // a는 지금 Cat", 8: "for (Animal x : zoo) x.sound();   // 뜨거운 호출 지점"}
for sc, code in CODE.items():
    a.add(a.text(36, 84, code, size=14, mono=True, weight="700"), show=[sc])

# 패널
a.static(a.rect(20, 110, 210, 170, C["blue"][1], C["blue"][0], rx=10, sw=1.3) +
         a.text(32, 130, "🟦 스택", size=12, weight="700", color=C["blue"][0]))
a.static(a.rect(20, 292, 210, 198, "#FFFFFF", C["gray"][0], rx=10, sw=1.2) +
         a.text(32, 312, "출력 / 결과", size=12, weight="700", color=MUTED))
a.static(a.rect(244, 110, 226, 380, C["orange"][1], C["orange"][0], rx=10, sw=1.3) +
         a.text(256, 130, "🟧 힙", size=12, weight="700", color=C["orange"][0]))
a.static(a.rect(484, 110, 296, 380, C["purple"][1], C["purple"][0], rx=10, sw=1.3) +
         a.text(496, 130, "🟪 메서드 영역: 설계도 + 메서드 표", size=12, weight="700", color=C["purple"][0]))

# 설계도 카드 (메서드 표)
CARDS = {"Animal": (142, [("sound()", "Animal.sound"), ("intro()", "Animal.intro")]),
         "Dog": (258, [("sound()", "Dog.sound  (재정의)"), ("intro()", "Animal.intro"), ("fetch()", "Dog.fetch")]),
         "Cat": (392, [("sound()", "Cat.sound  (재정의)"), ("intro()", "Animal.intro")])}
def card(name, hl_row=None, hl_card=False, red=False):
    y, rows = CARDS[name]
    h = 30 + 24 * len(rows)
    line, fill = (C["red"] if red else C["yellow"]) if hl_card else ("#7048E8", "#FFFFFF")
    out = a.rect(498, y, 268, h, fill, line, rx=8, sw=1.8 if hl_card else 1.2)
    title = f"{name}" + ("  (extends Animal)" if name != "Animal" else "")
    out += a.text(510, y + 19, title, size=12.5, weight="700", color=C["purple"][0])
    for i, (m, impl) in enumerate(rows):
        ry = y + 26 + i * 24
        if hl_row == i:
            out += a.rect(504, ry, 256, 22, C["yellow"][1], C["yellow"][0], rx=4, sw=1.2)
        out += a.text(512, ry + 16, m, size=12, mono=True, weight="700" if hl_row == i else None)
        out += a.text(590, ry + 16, "→ " + impl, size=12, mono=True, color=SUB)
    return out

for sc in range(1, 9):
    hl = {2: {"Animal": (0, True)}, 3: {"Dog": (None, True)}, 4: {"Dog": (0, True)}, 5: {"Cat": (0, True)},
          6: {"Animal": (None, True)}, 7: {"Dog": (None, True)}, 8: {"Dog": (0, False)}}.get(sc, {})
    out = ""
    for name in CARDS:
        row, hc = hl.get(name, (None, False))
        out += card(name, hl_row=row, hl_card=hc, red=(sc == 6 and name == "Animal"))
    a.add(out, show=[sc])
a.add(a.text(632, 236, "fetch() 없음!", size=12, weight="700", color=C["red"][0], anchor="middle"), show=[6])

# 객체
def obj(y, cls, hl=False, gray=False, red=False):
    line, fill = (C["red"] if red else C["yellow"]) if hl else (C["gray"] if gray else C["orange"])
    out = a.rect(258, y, 198, 88, fill, line, rx=8, sw=1.8 if hl else 1.3)
    out += a.text(270, y + 20, f"{cls} 객체", size=12.5, weight="700", color=line)
    out += a.rect(268, y + 30, 178, 24, "#FFFFFF", C["gray"][0], rx=3, sw=1)
    out += a.text(276, y + 47, f"머리말: 클래스 포인터 → {cls}", size=11, color=SUB)
    out += a.rect(268, y + 58, 178, 22, "#FFFFFF", C["gray"][0], rx=3, sw=1)
    out += a.text(276, y + 74, "(필드들)", size=11, color=MUTED)
    return out
DOG_Y, CAT_Y = 150, 330
for sc in range(1, 9):
    a.add(obj(DOG_Y, "Dog", hl=sc in (1, 3, 4)) + obj(CAT_Y, "Cat", hl=sc in (5, 7), red=sc == 7, gray=sc < 5), show=[sc])

# 클래스 포인터 화살표
a.add(a.path_arrow(f"M 446 {DOG_Y + 42} C 480 {DOG_Y + 42}, 470 270, 496 272", "purple", sw=2), show=[3, 4])
a.add(a.path_arrow(f"M 446 {CAT_Y + 42} C 480 {CAT_Y + 42}, 470 404, 496 406", "purple", sw=2), show=[5, 7])

# 스택 변수 a
def var(target_y, label="Animal a", hl=False):
    out = a.box(32, 150, 186, 34, "yellow" if hl else "blue", "", size=12)
    out += a.text(44, 172, label, size=13, mono=True, weight="700")
    out += a.text(206, 173, "●", size=15, color=C["blue"][0], anchor="middle")
    out += a.path_arrow(f"M 210 167 C 235 167, 232 {target_y}, 256 {target_y}", "blue", sw=1.8)
    return out
for sc in range(1, 9):
    ty = DOG_Y + 20 if sc <= 4 or sc in (6, 8) else CAT_Y + 20
    a.add(var(ty, hl=sc in (1, 5)), show=[sc])
a.add(a.text(44, 210, "변수 타입: Animal", size=11.5, color=SUB) +
      a.text(44, 228, "객체 타입: 따라가 봐야 앎", size=11.5, color=SUB), show=[1, 2, 3, 4, 5, 6, 7, 8])

# 결과 패널
RES = {2: [("invokevirtual", SUB), ("  Animal.sound", SUB)],
       3: [("invokevirtual", SUB), ("  Animal.sound", SUB), ("→ 객체를 따라가는 중…", SUB)],
       4: [("invokevirtual", SUB), ("  Animal.sound", SUB), ("멍멍", C["green"][0])],
       5: [("멍멍", SUB), ("야옹", C["green"][0])],
       6: [("컴파일 오류:", C["red"][0]), ("cannot find symbol", C["red"][0]), ("fetch()", C["red"][0])],
       7: [("checkcast Dog", SUB), ("→ 진짜 클래스는 Cat", SUB), ("ClassCastException", C["red"][0])],
       8: [("타입 1종: 인라인", C["green"][0]), ("타입 2종: 인라인", C["green"][0]), ("타입 4종: 표 찾기", C["orange"][0]), ("(실측 1.5 / 1.5 / 3.1 ns)", SUB)]}
for sc, lines in RES.items():
    out = ""
    for i, (t, col) in enumerate(lines):
        out += a.text(34, 340 + i * 24, t, size=12.5, mono=True, weight="700", color=col)
    a.add(out, show=[sc])
a.add(a.text(34, 340, "(아직 호출 전)", size=12, color=MUTED), show=[1])
a.add(a.badge(262, 448, "컴파일: 변수 타입 / 실행: 객체", "purple", size=11), show=[2, 3, 4])
a.add(a.badge(268, 448, "같은 코드, 다른 동작", "green", size=11.5), show=[5])
a.add(a.badge(262, 448, "JIT: 보통은 표도 안 거침", "green", size=11), show=[8])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("04-11_dynamic-dispatch.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
