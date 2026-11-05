"""15-06 메서드 호출 명령어 5종 — vtable·itable로 '실제로 부를 메서드' 찾기"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = "\u00a0"
a = Anim(W, H, "어느 메서드를 부를까", "invoke* · vtable · itable · inline cache",
         "JVM의 메서드 호출 명령은 다섯 가지예요. invokestatic(정적 메서드)과 invokespecial(생성자, super 호출)은 컴파일할 때 정한 메서드를 그대로 불러요. "
         "invokevirtual은 클래스 타입으로 부르는 인스턴스 메서드, invokeinterface는 인터페이스 타입으로 부르는 메서드라서, "
         "실행할 때 객체의 실제 클래스를 보고 메서드를 골라요. HotSpot은 클래스마다 가상 메서드 표(vtable)를 두어 같은 메서드가 하위 클래스에서도 같은 번호를 갖게 하고, "
         "인터페이스 호출은 인터페이스 표(itable)에서 먼저 인터페이스를 찾은 뒤 번호로 고르기 때문에 조금 더 일이 많아요. "
         "JIT은 호출 지점이 실제로 본 타입이 하나나 둘이면 타입 검사 후 직접 호출(인라인)로 바꾸고, 셋 이상이면 표를 거쳐 불러요. invokedynamic은 무엇을 부를지를 처음 실행할 때 부트스트랩 메서드가 정해요.",
         scenes=[(4.8, "① 호출 명령 다섯 가지 — 컴파일 때 정할까, 실행 때 고를까"),
                 (4.6, "② vtable: 같은 메서드는 하위 클래스에서도 같은 번호"),
                 (4.8, "③ invokevirtual: 번호는 한 번 정하고, 표는 객체의 실제 클래스 것을"),
                 (4.8, "④ invokeinterface: itable에서 인터페이스를 먼저 찾고 나서"),
                 (4.8, "⑤ JIT의 인라인 캐시: 본 타입이 1~2개면 직접 부르고, 많아지면 표로"),
                 (4.6, "⑥ 이름 + 디스크립터로 연결 — 따로 컴파일하면 링크 오류"),
                 (4.8, "⑦ 정리: 동적으로 고르는 건 private·static·final이 아닌 인스턴스 메서드뿐")])

ALL = list(range(1, 8))


def strip(code, show, size=12.4):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# ── ① 다섯 명령 ─────────────────────────────────────────────────────
rows = [("invokestatic", "static 메서드", "Math.max(1, 2)", "green", "컴파일 때 정함"),
        ("invokespecial", "생성자 · super.m()", "new Circle(2) · super.speak()", "green", "컴파일 때 정함"),
        ("invokevirtual", "클래스 타입의 인스턴스 메서드", "dog.speak() · list.size()(ArrayList)", "orange", "실행 때 vtable로"),
        ("invokeinterface", "인터페이스 타입의 메서드", "shape.area() · list.size()(List)", "orange", "실행 때 itable로"),
        ("invokedynamic", "무엇을 부를지 처음 실행 때 결정", "람다 · 문자열 + · 레코드 toString", "purple", "부트스트랩이 정함")]
for k, (op, what, ex, col, how) in enumerate(rows):
    y = 120 + k * 52
    line, fill = C[col]
    a.add(a.rect(40, y, 170, 40, fill, line, rx=8, sw=1.5) + a.text(125, y + 25, op, size=12.5, anchor="middle", weight="700", color=line, mono=True)
          + a.text(226, y + 17, what, size=12, weight="700", color=TEXT) + a.text(226, y + 34, ex, size=11, color=SUB, mono=True)
          + a.rect(612, y + 8, 148, 24, "#FFFFFF", line, rx=12, sw=1.2) + a.text(686, y + 25, how, size=11, anchor="middle", weight="700", color=line), show=[1])
strip("javap -c 로 본 calls() — 호출 12곳이 다섯 명령으로 나뉘었어요", [1])
note(["static·생성자·super 호출은 어느 메서드인지 컴파일할 때 확정돼요. 상수 풀의 참조를 한 번 해석하면 끝이에요.",
      "인스턴스 메서드는 변수의 타입이 아니라 객체의 실제 클래스에 따라 달라지니, 실행할 때마다 골라야 해요.",
      "같은 list.size()도 변수 타입이 List면 invokeinterface, ArrayList면 invokevirtual이에요(실습 ①)."], [1])

# ── ②~③ vtable ──────────────────────────────────────────────────────
def vtable(x, title, entries, show, hl=None):
    a.add(a.rect(x, 128, 230, 30, C["purple"][1], C["purple"][0], rx=6, sw=1.4) + a.text(x + 115, 148, title, size=12, anchor="middle", weight="700", color=C["purple"][0]), show=show)
    for k, (idx, txt, col) in enumerate(entries):
        y = 162 + k * 34
        line, fill = C[col]
        a.add(a.rect(x, y, 230, 30, fill, line, rx=4, sw=1.2) + a.text(x + 10, y + 20, idx, size=11, color=MUTED, mono=True)
              + a.text(x + 44, y + 20, txt, size=11.5, color=TEXT, mono=True), show=show)
    if hl is not None:
        y = 162 + hl * 34
        a.add(a.rect(x - 3, y - 3, 236, 36, "none", C["yellow"][0], rx=6, sw=3), show=show)


A_ENT = [("0-4", "Object의 메서드 5개", "gray"), ("5", "PubAnimal.speak", "blue"), ("6", "PubAnimal.eat", "blue")]
D_ENT = [("0-4", "Object의 메서드 5개", "gray"), ("5", "PubDog.speak  ← 재정의", "orange"), ("6", "PubAnimal.eat  (물려받음)", "blue"), ("7", "PubDog.fetch  ← 새 칸", "green")]
vtable(60, "PubAnimal의 vtable (7칸)", A_ENT, [2])
vtable(400, "PubDog의 vtable (8칸)", D_ENT, [2])
a.add(a.path_arrow("M 290 212 C 340 212, 350 212, 398 212", "orange", sw=2, dash="5 3"), show=[2])
a.add(a.text(345, 204, "같은 5번", size=11, anchor="middle", weight="700", color=C["orange"][0]), show=[2])
strip("class PubDog extends PubAnimal { @Override public void speak() {…} public void fetch() {…} }", [2], size=11.6)
note(["클래스마다 vtable이 있어요. 하위 클래스는 부모의 표를 그대로 복사한 뒤, 재정의한 메서드의 칸만 바꾸고 새 메서드를 뒤에 붙여요.",
      "그래서 speak는 PubAnimal에서도 PubDog에서도 5번이에요. 실측(jcmd VM.classes -verbose): Object 5칸, PubAnimal 7칸, PubDog 8칸.",
      "private·static·final 메서드와 생성자는 칸이 없어요(고를 일이 없으니까요). final 클래스 String도 Object의 5칸뿐이에요."], [2])

# ③ invokevirtual 동작
a.add(a.rect(40, 150, 150, 92, C["orange"][1], C["orange"][0], rx=8, sw=1.5)
      + a.text(115, 168, "a가 가리키는 객체", size=11, anchor="middle", weight="700", color=C["orange"][0])
      + a.rect(52, 176, 126, 24, "#FFFFFF", C["gray"][0], rx=4, sw=1) + a.text(115, 192, "마크 워드", size=10.5, anchor="middle", color=MUTED)
      + a.rect(52, 204, 126, 26, "#FFFFFF", C["purple"][0], rx=4, sw=1.4) + a.text(115, 221, "클래스 포인터", size=10.5, anchor="middle", weight="700", color=C["purple"][0]), show=[3])
vtable(400, "PubDog의 vtable", D_ENT, [3], hl=1)
a.add(a.path_arrow("M 180 217 C 260 217, 300 150, 396 143", "purple", sw=2.2), show=[3])
a.add(a.path_arrow("M 632 212 C 680 212, 700 250, 700 300", "orange", sw=2.2), show=[3])
a.add(a.rect(620, 302, 150, 30, C["orange"][1], C["orange"][0], rx=6, sw=1.5) + a.text(695, 322, "PubDog.speak() 실행", size=11.5, anchor="middle", weight="700", color=C["orange"][0]), show=[3])
a.add(a.rect(40, 262, 330, 112, "#FFFFFF", C["gray"][0], rx=8, sw=1.2)
      + a.text(52, 284, "PubAnimal a = new PubDog(); a.speak();", size=11.3, mono=True, weight="700", color=TEXT)
      + a.text(52, 308, "① 처음 한 번: Methodref PubAnimal.speak:()V 해석", size=11, color=SUB)
      + a.text(52, 328, "    → 'vtable 5번'으로 기억", size=11, color=SUB)
      + a.text(52, 350, "② 실행할 때마다: 객체 → 클래스 → vtable[5] → 호출", size=11, color=SUB)
      + a.text(52, 368, "    (메모리 읽기 2~3번 + 간접 점프)", size=11, color=MUTED), show=[3])
strip("invokevirtual #n  // Method PubAnimal.speak:()V — 변수 타입은 PubAnimal, 객체는 PubDog", [3], size=11.6)
note(["바이트코드에는 PubAnimal.speak라고 적혀 있지만, 실제로 불리는 건 객체의 클래스(PubDog)의 5번 칸이에요.",
      "번호를 찾는 일(해석)은 처음 한 번만, 그 뒤로는 표에서 번호로 바로 꺼내요. 이게 '동적 디스패치'의 실체예요.",
      "그래서 하위 클래스가 몇 단계든 호출 비용이 같아요. 표의 칸 수가 아니라 번호로 찾으니까요."], [3])

# ── ④ itable ────────────────────────────────────────────────────────
a.add(a.rect(40, 128, 300, 30, C["purple"][1], C["purple"][0], rx=6, sw=1.4) + a.text(190, 148, "Circle의 itable (6칸)", size=12, anchor="middle", weight="700", color=C["purple"][0]), show=[4])
IT = [("(Shape, 위치)", "blue", 2), ("끝 표시", "gray", 2), ("area → Circle.area", "orange", 1), ("name → Shape.name (default)", "orange", 1)]
yy = 162
for txt, col, n in IT:
    line, fill = C[col]
    h = 30 * n + (n - 1) * 4
    a.add(a.rect(40, yy, 300, h, fill, line, rx=4, sw=1.2) + a.text(54, yy + h / 2 + 4, txt, size=11.5, color=TEXT, mono=True)
          + a.text(330, yy + h / 2 + 4, f"{n}칸", size=10, anchor="end", color=MUTED), show=[4])
    yy += h + 4
a.add(a.rect(372, 128, 388, 246, "#FFFFFF", C["gray"][0], rx=8, sw=1.2)
      + a.text(386, 152, "Shape s = …; s.area();  →  invokeinterface", size=11.3, mono=True, weight="700", color=TEXT)
      + a.text(386, 180, "① 객체의 클래스(Circle)에서 itable을 찾아요", size=11.3, color=SUB)
      + a.text(386, 204, "② 앞쪽 목록에서 'Shape'를 찾아 위치를 얻어요", size=11.3, color=SUB)
      + a.text(386, 224, "    — 구현한 인터페이스가 많으면 여러 번 비교", size=11, color=MUTED)
      + a.text(386, 248, "③ 그 위치에서 area의 번호(0번) 칸을 꺼내 호출", size=11.3, color=SUB)
      + a.text(386, 284, "vtable: 번호 하나로 바로", size=11.5, weight="700", color=C["green"][0])
      + a.text(386, 306, "itable: 인터페이스 찾기 + 번호", size=11.5, weight="700", color=C["orange"][0])
      + a.text(386, 336, "실측 itable 길이: Circle 6칸 · String 21칸 · ArrayList 89칸", size=11, color=MUTED)
      + a.text(386, 356, "(인터페이스마다 2칸 + 메서드마다 1칸 + 끝 2칸)", size=11, color=MUTED), show=[4])
strip("한 클래스가 여러 인터페이스를 구현하니, 인터페이스 메서드는 클래스마다 번호가 다를 수 있어요", [4], size=11.6)
note(["클래스는 부모가 하나라 vtable 번호를 물려줄 수 있지만, 인터페이스는 여러 개를 섞어 구현하니 전역 번호를 정할 수 없어요.",
      "그래서 클래스마다 '이 인터페이스의 메서드들은 내 표의 어디부터'를 적은 itable을 두고, 호출할 때 인터페이스를 먼저 찾아요.",
      "default 메서드(name)도 구현 클래스의 itable과 vtable에 칸을 받아요."], [4])

# ── ⑤ 인라인 캐시 ───────────────────────────────────────────────────
bars = [("추상 클래스", [0.79, 1.03, 5.33, 6.43], "blue"), ("인터페이스", [0.55, 1.04, 6.62, 8.65], "orange")]
a.add(a.text(52, 132, "한 호출 지점이 실제로 만난 타입 수 → 호출 한 번 시간 (ns, 5천만 번 중 최소)", size=11.5, weight="700", color=TEXT), show=[5])
for t in range(4):
    x0 = 70 + t * 175
    a.add(a.text(x0 + 60, 350, f"타입 {t + 1}개", size=11.5, anchor="middle", weight="700", color=TEXT), show=[5])
    mode = ["단형: 검사 + 인라인", "이형: 검사 2번 + 인라인", "메가모픽: 표를 거쳐", "메가모픽: 표를 거쳐"][t]
    a.add(a.text(x0 + 60, 370, mode, size=10.5, anchor="middle", weight="700", color=C["green"][0] if t < 2 else C["red"][0]), show=[5])
    for b, (nm, vals, col) in enumerate(bars):
        line, fill = C[col]
        hgt = vals[t] / 9.0 * 140
        x = x0 + 18 + b * 50
        a.add(a.rect(x, 330 - hgt, 40, hgt, fill, line, rx=3, sw=1.3) + a.text(x + 20, 324 - hgt, f"{vals[t]:.2f}", size=10.5, anchor="middle", color=line, weight="700"), show=[5])
a.add(a.rect(52, 146, 12, 12, C["blue"][1], C["blue"][0], rx=2) + a.text(70, 157, "추상 클래스(invokevirtual)", size=10.5, color=SUB)
      + a.rect(260, 146, 12, 12, C["orange"][1], C["orange"][0], rx=2) + a.text(278, 157, "인터페이스(invokeinterface)", size=10.5, color=SUB), show=[5])
strip("JIT: if (클래스 == Op1) { x + 1 }  ← 타입이 하나뿐이면 표를 안 보고 몸체를 붙여 넣어요", [5], size=11.6)
note(["JIT은 호출 지점마다 '지금까지 본 타입'을 기억해요. 1개면 타입 검사 한 번 후 메서드 몸체를 그대로 붙이고(인라인),",
      "2개면 검사를 두 번 해요. 3개 이상이 되면 인라인을 포기하고 vtable·itable을 거쳐 불러요 — 5~8배 느려졌어요.",
      "다형일 때는 itable을 쓰는 인터페이스가 추상 클래스보다 조금 더 느렸어요(6.43 vs 8.65 ns, 17장)."], [5])

# ── ⑥ 링크 오류 ─────────────────────────────────────────────────────
errs = [("인터페이스에 추상 메서드 추가 (구현은 옛 파일)", "AbstractMethodError: Receiver class Impl does not define or inherit … 'abstract void b()'"),
        ("인스턴스 메서드를 static으로", "IncompatibleClassChangeError: Expecting non-static method 'void Lib.go()'"),
        ("매개변수 int → long", "NoSuchMethodError: 'void Lib.go(int)'"),
        ("클래스를 인터페이스로", "IncompatibleClassChangeError: Found interface Lib, but class was expected")]
for k, (what, msg) in enumerate(errs):
    y = 124 + k * 64
    a.add(a.rect(40, y, 720, 54, C["red"][1], C["red"][0], rx=8, sw=1.2)
          + a.text(54, y + 22, what, size=12, weight="700", color=TEXT)
          + a.text(54, y + 42, msg, size=10.8, color=C["red"][0], mono=True), show=[6])
strip("Caller는 그대로 두고 Lib만 바꿔 다시 컴파일 → 실행하면", [6])
note(["호출 명령은 '클래스 + 이름 + 디스크립터'와 '어떤 종류의 호출인가'를 클래스 파일에 박아 둬요.",
      "실행 중 해석할 때 그 약속과 실제 클래스가 다르면 링크 오류가 나요. 컴파일 오류가 아니라 실행 중 오류라는 게 함정이에요.",
      "라이브러리 버전이 섞였을 때 가장 흔히 보는 오류들이에요(15-08, 15-10)."], [6], "red")

# ── ⑦ 정리 ──────────────────────────────────────────────────────────
summ = [("static 메서드", "invokestatic", "컴파일 때", "green"), ("생성자 · super.m()", "invokespecial", "컴파일 때", "green"),
        ("private 메서드", "invokevirtual(11+) · 그래도 고르지 않음", "컴파일 때", "green"), ("final 메서드 · final 클래스의 메서드", "invokevirtual", "칸이 없음 — 바로", "green"),
        ("일반 인스턴스 메서드", "invokevirtual", "실행 때 vtable", "orange"), ("인터페이스 메서드", "invokeinterface", "실행 때 itable", "orange"),
        ("필드 읽기 x.f", "getfield", "변수 타입으로 정함", "gray")]
for k, (what, op, when, col) in enumerate(summ):
    y = 120 + k * 38
    line, fill = C[col]
    a.add(a.rect(40, y, 720, 32, fill, line, rx=6, sw=1.1) + a.text(54, y + 21, what, size=11.8, weight="700", color=TEXT)
          + a.text(330, y + 21, op, size=11, color=SUB, mono=True) + a.text(746, y + 21, when, size=11.5, anchor="end", weight="700", color=line), show=[7])
strip("A x = new B();  x.who() → B · x.s() → A · x.callP() → A의 private · x.f → A의 필드", [7], size=11.6)
note(["동적으로 고르는 건 '재정의될 수 있는 인스턴스 메서드'뿐이에요. static·private·final 메서드와 필드는 변수의 타입대로예요.",
      "HotSpot의 함정 하나: package-private 메서드는 재정의할 때도 새 칸을 하나 더 받아요(다른 패키지의 하위 클래스 때문, 실측 Dog 9칸).",
      "invokedynamic은 다섯째 길 — 무엇을 부를지 자체를 처음 실행 때 정해요(15-07)."], [7])

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "15-06_dispatch.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
