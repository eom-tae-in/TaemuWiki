"""11-04 변수 캡처 — 람다는 지역 변수의 '값'을 복사해 들고 다녀요. 프레임이 사라져도 살아남고, 그래서 바뀌면 안 돼요"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 540
NB = " "
a = Anim(W, H, "람다의 변수 캡처", "값을 복사해서 들고 다녀요",
         "람다가 바깥 지역 변수를 쓰면, 람다 객체를 만들 때 그 변수의 값을 복사해 객체 안에 넣어 둬요. 지역 변수는 메서드의 스택 프레임에 있어서 "
         "메서드가 끝나면 사라지지만, 람다 객체는 힙에 있어서 그 뒤에도 살아남아 복사본으로 일해요. 만약 원래 변수를 바꿀 수 있다면 복사본과 원본이 "
         "서로 다른 값을 갖게 되니, 자바는 캡처하는 지역 변수를 사실상 final로 제한해요. 참조 변수라면 복사되는 건 화살표(참조값)라서 가리키는 객체의 "
         "내용은 여전히 바뀔 수 있고, 필드는 복사하지 않고 this를 통해 매번 읽어요.",
         scenes=[(3.0, "① 람다를 만들 때 name·count의 값을 람다 객체 안에 복사해요"),
                 (3.0, "② 메서드가 끝나 프레임이 사라져도 람다 객체는 복사본으로 일해요"),
                 (3.2, "③ 만약 count++이 된다면? 원본 4, 복사본 3 — 그래서 컴파일러가 막아요"),
                 (3.2, "④ 참조를 캡처하면 화살표가 복사돼요 — 리스트 내용은 여전히 바뀌어요"),
                 (3.0, "⑤ 필드는 복사하지 않아요 — this를 붙잡고 매번 읽어요"),
                 (3.2, "⑥ javac의 눈: 캡처한 값은 lambda$ 메서드의 앞쪽 인자가 돼요"),
                 (3.6, "⑦ 값 복사 + 사실상 final = 프레임이 사라져도 안전")])

SX, SY, SWD, SHT = 24, 112, 300, 252          # 스택 패널
HX, HY, HWD, HHT = 340, 112, 436, 252         # 힙 패널


def panels(stack_label="스택 (main 스레드)", heap_label="힙"):
    out = a.rect(SX, SY, SWD, SHT, "#FFFFFF", "#D6D2C8", rx=10)
    out += a.text(SX + 14, SY + 22, stack_label, size=12.5, weight="700", color=SUB)
    out += a.rect(HX, HY, HWD, HHT, "#FFFFFF", "#D6D2C8", rx=10)
    out += a.text(HX + 14, HY + 22, heap_label, size=12.5, weight="700", color=SUB)
    return out


def frame(x, y, w, title, rows, color="blue", gone=False, hl=()):
    """rows: [(이름, 값 문자열 또는 None=참조점)]"""
    line, fill = C[color]
    h = 34 + 30 * len(rows)
    out = a.rect(x, y, w, h, C["gray"][1] if gone else fill, MUTED if gone else line, rx=8, sw=1.4, dash="5 4" if gone else None)
    out += a.text(x + 12, y + 21, title, size=12.5, mono=True, weight="700", color=MUTED if gone else line)
    for i, (n, v) in enumerate(rows):
        yy = y + 34 + i * 30
        rc = "yellow" if n in hl else None
        if rc:
            out += a.rect(x + 8, yy - 2, w - 16, 26, C[rc][1], C[rc][0], rx=5, sw=1.2)
        out += a.text(x + 18, yy + 16, n, size=12.5, mono=True, color=MUTED if gone else TEXT)
        if v is None:
            out += f'<circle cx="{x + w - 28}" cy="{yy + 11}" r="4.5" fill="{MUTED if gone else line}"/>'
        else:
            out += a.text(x + w - 22, yy + 16, v, size=13, mono=True, weight="700", anchor="end", color=MUTED if gone else TEXT)
    return out


def obj(x, y, w, title, rows, color="orange", hl=(), bad=()):
    line, fill = C[color]
    h = 34 + 28 * len(rows)
    out = a.rect(x, y, w, h, fill, line, rx=8, sw=1.4)
    out += a.text(x + 12, y + 21, title, size=12, weight="700", color=line)
    for i, (n, v) in enumerate(rows):
        yy = y + 32 + i * 28
        if n in hl or n in bad:
            c = "red" if n in bad else "yellow"
            out += a.rect(x + 8, yy - 2, w - 16, 24, C[c][1], C[c][0], rx=5, sw=1.2)
        out += a.text(x + 18, yy + 15, n, size=12, mono=True)
        if v is None:
            out += f'<circle cx="{x + w - 26}" cy="{yy + 10}" r="4.5" fill="{line}"/>'
        else:
            out += a.text(x + w - 20, yy + 15, v, size=12.5, mono=True, weight="700", anchor="end")
    return out


def box(x, y, w, h, label, color="gray", size=13):
    line, fill = C[color]
    return a.rect(x, y, w, h, fill, line, rx=7, sw=1.3) + a.text(x + w / 2, y + h / 2 + 5, label, size=size, mono=True, weight="700", anchor="middle")


def strip(code, color="yellow"):
    line, fill = C[color]
    return a.rect(24, 60, 752, 40, fill, line, rx=8, sw=1.4) + a.text(40, 86, code.replace(" ", NB), size=13, mono=True, weight="700")


def note(lines, color="gray"):
    line, fill = C[color]
    out = a.rect(24, 376, 752, 92, fill if color != "gray" else "#FFFFFF", line if color != "gray" else "#D6D2C8", rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(42, 401 + k * 25, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    return out


def ptr(x1, y1, x2, y2, color="blue", dash=None):
    mx = (x1 + x2) / 2
    return a.path_arrow(f"M {x1} {y1} C {mx} {y1}, {mx} {y2}, {x2} {y2}", color=color, sw=1.5, dash=dash)


KIM = (640, 150, 110, 34)   # "kim" 문자열 객체


def kim():
    return box(*KIM, '"kim"', "gray")


LAM = (380, 220, 230, 90)   # 람다 객체

# ① 생성
a.add(strip('String name = "kim"; int count = 3;  Supplier<String> g = () -> name.repeat(count);'), show=[1])
a.add(panels(), show=[1, 2, 3])
a.add(frame(40, 146, 266, "makeGreeter()", [("name", None), ("count", "3")], hl=("name", "count")), show=[1])
a.add(frame(40, 262, 266, "main()", [("g", None)]), show=[1])
a.add(kim() + obj(LAM[0], LAM[1], LAM[2], "람다 객체 (Supplier 구현)", [("캡처한 name", None), ("캡처한 count", "3")], hl=("캡처한 name", "캡처한 count")), show=[1])
a.add(ptr(278, 191, KIM[0], KIM[1] + 17) + ptr(LAM[0] + LAM[2] - 26, LAM[1] + 42, KIM[0] + 30, KIM[1] + 34, "orange")
      + ptr(278, 307, LAM[0], LAM[1] + 45, "green"), show=[1])
a.add(note(["람다 객체를 만드는 순간, 쓰는 지역 변수의 '값'을 객체 안에 복사해요", "count는 3이라는 값이, name은 \"kim\"을 가리키는 화살표(참조값)가 복사돼요."]), show=[1])

# ② 메서드 종료
a.add(strip('return g;   // makeGreeter()가 끝나고 프레임이 사라져요 …  나중에 g.get()'), show=[2])
a.add(frame(40, 146, 266, "makeGreeter() — 끝남", [("name", None), ("count", "3")], gone=True), show=[2])
a.add(frame(40, 262, 266, "main()", [("g", None)]), show=[2])
a.add(kim() + obj(LAM[0], LAM[1], LAM[2], "람다 객체 (Supplier 구현)", [("캡처한 name", None), ("캡처한 count", "3")]), show=[2])
a.add(ptr(LAM[0] + LAM[2] - 26, LAM[1] + 42, KIM[0] + 30, KIM[1] + 34, "orange") + ptr(278, 307, LAM[0], LAM[1] + 45, "green")
      + a.text(HX + HWD - 14, HY + 22, 'g.get() → "kimkimkim"', size=12.5, mono=True, weight="700", anchor="end", color=C["green"][0]), show=[2])
a.add(note(["지역 변수는 프레임과 함께 사라지지만, 람다 객체는 힙에서 살아남아요", "그래서 람다는 원래 변수가 아니라 복사본을 써야 해요. 다른 스레드에서 나중에 실행돼도 마찬가지예요."], "green"), show=[2])

# ③ 만약 바꿀 수 있다면
a.add(strip('Supplier<String> g = () -> name.repeat(count);   count++;   // 만약 이게 된다면?', 'red'), show=[3])
a.add(frame(40, 146, 266, "makeGreeter()", [("name", None), ("count", "4  ← count++")], hl=("count",)), show=[3])
a.add(frame(40, 262, 266, "main()", [("g", None)]), show=[3])
a.add(kim() + obj(LAM[0], LAM[1], LAM[2], "람다 객체 (Supplier 구현)", [("캡처한 name", None), ("캡처한 count", "3 ?")], bad=("캡처한 count",)), show=[3])
a.add(ptr(278, 191, KIM[0], KIM[1] + 17) + ptr(LAM[0] + LAM[2] - 26, LAM[1] + 42, KIM[0] + 30, KIM[1] + 34, "orange") + ptr(278, 307, LAM[0], LAM[1] + 45, "green"), show=[3])
a.add(note(["원본은 4, 복사본은 3 — 어느 쪽이 진짜인지 알 수 없게 돼요", "error: local variables referenced from a lambda expression must be final or effectively final"], "red"), show=[3])

# ④ 참조 캡처
a.add(strip('List<String> list = …;  Supplier<Integer> s = () -> list.size();  list.add("y");'), show=[4])
a.add(panels(), show=[4, 5])
a.add(frame(40, 146, 266, "main()", [("list", None), ("s", None)], hl=("list",)), show=[4])
LST = (600, 150, 160, 70)
a.add(a.rect(*LST, C["blue"][1], C["blue"][0], rx=8, sw=1.4) + a.text(LST[0] + 12, LST[1] + 22, "ArrayList", size=12, weight="700", color=C["blue"][0])
      + a.text(LST[0] + 12, LST[1] + 50, '["x", "y"]', size=13, mono=True, weight="700") + a.text(LST[0] + LST[2] - 10, LST[1] + 50, "← add", size=11, anchor="end", color=C["red"][0], weight="700"), show=[4])
a.add(obj(370, 250, 200, "람다 객체", [("캡처한 list", None)], hl=("캡처한 list",)), show=[4])
a.add(ptr(278, 191, LST[0], LST[1] + 25) + ptr(370 + 200 - 26, 250 + 42, LST[0] + 40, LST[1] + LST[3], "orange") + ptr(278, 221, 370, 270, "green"), show=[4])
a.add(note(["복사되는 건 변수의 값 — 참조 변수라면 '화살표'예요", "list 변수는 바꿀 수 없지만, 같은 리스트 객체의 내용은 바뀌어요 → s.get() = 2"]), show=[4])

# ⑤ 필드는 this로
a.add(strip("int field = 10;   Supplier<Integer> readField() { return () -> field; }   obj.field = 99;"), show=[5])
a.add(frame(40, 146, 266, "main()", [("obj", None), ("f", None)]), show=[5])
OBJ = (600, 140, 160, 70)
a.add(a.rect(*OBJ, C["purple"][1], C["purple"][0], rx=8, sw=1.4) + a.text(OBJ[0] + 12, OBJ[1] + 22, "CaptureDemo 객체", size=12, weight="700", color=C["purple"][0])
      + a.text(OBJ[0] + 18, OBJ[1] + 50, "field", size=12, mono=True) + a.text(OBJ[0] + OBJ[2] - 16, OBJ[1] + 50, "99", size=13, mono=True, weight="700", anchor="end"), show=[5])
a.add(obj(370, 250, 200, "람다 객체", [("캡처한 this", None)], hl=("캡처한 this",)), show=[5])
a.add(ptr(278, 191, OBJ[0], OBJ[1] + 25) + ptr(370 + 200 - 26, 250 + 42, OBJ[0] + 40, OBJ[1] + OBJ[3], "orange") + ptr(278, 221, 370, 270, "green"), show=[5])
a.add(note(["필드를 쓰면 람다는 this(바깥 객체)를 붙잡고, 실행할 때마다 this.field를 읽어요", "그래서 필드는 바꿔도 되고, 바꾼 값(99)이 보여요. 대신 람다가 살아 있는 동안 바깥 객체도 살아 있어요."], "yellow"), show=[5])

# ⑥ javac의 눈
CODE = ["// 소스", 'static Supplier<String> makeGreeter() { String name = "kim"; int count = 3;',
        "                                        return () -> name.repeat(count); }", "",
        "// javac가 만든 것 (javap -p, 매개변수 이름은 설명용)", "private static String lambda$makeGreeter$0(String name, int count)  // 캡처한 값이 앞쪽 인자",
        "invokedynamic get(String, int) → Supplier   // 실행 중에 캡처 값을 넣은 객체를 만듦(11-06)"]
cd = a.rect(24, 112, 752, 252, "#FFFFFF", "#D6D2C8", rx=10)
for k, s in enumerate(CODE):
    cd += a.text(42, 142 + k * 30, s.replace(" ", NB), size=12, mono=True, weight="700" if s.startswith("private") or s.startswith("invoke") else None,
                 color=MUTED if s.startswith("//") else (C["purple"][0] if s.startswith("private") or s.startswith("invoke") else TEXT))
a.add(cd, show=[6])
a.add(note(["람다 몸체는 private static 메서드가 되고, 캡처한 값은 그 메서드의 앞쪽 매개변수예요", "람다 객체는 그 값들을 필드로 들고 있다가, get()이 불리면 lambda$makeGreeter$0(name, count)를 불러요."]), show=[6])

# ⑦ 요약
SX2, SY2, SW2, SH2 = 24, 60, 752, 410
sm = a.rect(SX2, SY2, SW2, SH2, C["green"][1], C["green"][0], rx=12, sw=1.5)
sm += a.text(SX2 + SW2 / 2, SY2 + 40, "다섯 줄 요약", size=16, weight="700", anchor="middle")
LINES = [("람다는 지역 변수의 '값'을 복사해 들고 다녀요", "람다 객체를 만들 때 한 번 — 캡처 by 값"),
         ("프레임이 사라져도 람다 객체는 힙에서 살아남아요", "나중에, 다른 스레드에서 실행해도 복사본으로 일함"),
         ("그래서 캡처하는 지역 변수는 사실상 final", "원본과 복사본이 갈라지는 걸 처음부터 막음"),
         ("참조 변수는 화살표가 복사 — 객체 내용은 바뀔 수 있음", "리스트에 add는 되지만, 변수에 다른 리스트를 대입은 불가"),
         ("필드는 복사 안 함 — this를 붙잡고 매번 읽음", "바깥 객체의 수명이 람다만큼 늘어나요(누수 주의)")]
for k, (h1, h2) in enumerate(LINES):
    yy = SY2 + 86 + k * 64
    sm += a.rect(SX2 + 36, yy - 18, 30, 30, "#FFFFFF", C["green"][0], rx=15, sw=1.5)
    sm += a.text(SX2 + 51, yy + 2, str(k + 1), size=13, weight="700", anchor="middle", color=C["green"][0])
    sm += a.text(SX2 + 84, yy, h1, size=13.5, weight="700")
    sm += a.text(SX2 + 84, yy + 22, h2.replace(" ", NB), size=12, color=SUB)
a.add(sm, show=[7])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("11-04_capture.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
