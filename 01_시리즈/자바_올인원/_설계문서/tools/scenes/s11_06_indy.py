"""11-06 람다의 내부 구현 — javac는 몸체를 lambda$ 메서드로 옮기고 invokedynamic을 남긴다, 첫 실행에 LambdaMetafactory가 숨은 클래스를 만들고 호출 지점을 연결한다"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 540
NB = " "
a = Anim(W, H, "람다는 어떻게 객체가 될까", "invokedynamic과 LambdaMetafactory",
         "javac는 람다 몸체를 같은 클래스의 private 메서드 lambda$main$0으로 옮기고, 람다가 있던 자리에는 invokedynamic 명령 하나와 "
         "부트스트랩 메서드(LambdaMetafactory.metafactory) 정보를 남겨요. 구현 클래스 파일은 만들지 않아요. 실행 중 그 명령을 처음 만나면 JVM이 "
         "부트스트랩 메서드를 부르고, LambdaMetafactory는 함수형 인터페이스를 구현하는 숨은 클래스를 바이트코드로 직접 만들어요. 캡처한 값은 그 클래스의 "
         "final 필드가 되고, apply는 lambda$main$0을 불러요. 결과로 돌려준 호출 지점(CallSite)은 영구히 연결돼서, 두 번째부터는 부트스트랩 없이 "
         "생성자(캡처가 없으면 미리 만든 객체 하나)로 바로 가요.",
         scenes=[(3.2, "① javac: 몸체는 lambda$main$0 메서드로, 자리에는 invokedynamic만"),
                 (3.0, "② 첫 실행: 연결 안 된 호출 지점 → 부트스트랩 메서드 호출"),
                 (3.4, "③ LambdaMetafactory가 숨은 클래스 Tiny$$Lambda를 바이트코드로 만들어요"),
                 (3.0, "④ 호출 지점을 생성자에 영구 연결(ConstantCallSite)"),
                 (3.0, "⑤ new Tiny$$Lambda(10) → add.apply(5) → lambda$main$0(10, 5) = 15"),
                 (3.0, "⑥ 두 번째부터는 부트스트랩 없이 바로 — 캡처가 없으면 객체 하나를 재사용"),
                 (3.4, "⑦ 익명 클래스는 컴파일할 때 클래스 파일, 람다는 실행할 때 숨은 클래스"),
                 (3.6, "⑧ 클래스 파일은 하나, 구현 전략은 JVM이 실행 중에")])


def card(x, y, w, h, title, lines, color="gray", size=11.5, hl=(), dim=False):
    line, fill = C[color]
    if color == "gray":
        fill, line = "#FFFFFF", "#D6D2C8"
    out = a.rect(x, y, w, h, C["gray"][1] if dim else fill, MUTED if dim else line, rx=9, sw=1.4, dash="5 4" if dim else None)
    out += a.text(x + 12, y + 21, title, size=12, weight="700", color=MUTED if dim else (C[color][0] if color != "gray" else SUB))
    for k, s in enumerate(lines):
        yy = y + 44 + k * (size + 8)
        if k in hl:
            out += a.rect(x + 6, yy - size - 1, w - 12, size + 8, C["yellow"][1], C["yellow"][0], rx=4, sw=1)
        out += a.text(x + 14, yy, s.replace(" ", NB), size=size, mono=True, color=MUTED if dim else TEXT, weight="700" if k in hl else None)
    return out


def strip(code, color="yellow"):
    line, fill = C[color]
    return a.rect(24, 60, 752, 40, fill, line, rx=8, sw=1.4) + a.text(40, 86, code.replace(" ", NB), size=13, mono=True, weight="700")


def note(lines, color="gray"):
    line, fill = C[color]
    out = a.rect(24, 380, 752, 88, fill if color != "gray" else "#FFFFFF", line if color != "gray" else "#D6D2C8", rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(42, 405 + k * 25, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    return out


def arrow(x1, y1, x2, y2, color="gray", dash=None):
    mx = (x1 + x2) / 2
    return a.path_arrow(f"M {x1} {y1} C {mx} {y1}, {mx} {y2}, {x2} {y2}", color=color, sw=1.6, dash=dash)


SRC = 'int base = 10;  Function<Integer, Integer> add = x -> x + base;'
CLS = ["main:", "  bipush 10 → base", "  iload base", "  invokedynamic apply(int)", "        → Function   #0", "", "BootstrapMethods #0:",
       "  LambdaMetafactory.metafactory", "  (Object)Object · lambda$main$0", "  · (Integer)Integer"]
LAM = ["private static Integer", "  lambda$main$0(int base,", "                Integer x)", "  { return x + base; }"]

# ① javac
a.add(strip(SRC), show=[1])
a.add(card(24, 112, 380, 256, "Tiny.class — main 메서드", CLS, "blue", hl=(3, 4)), show=[1])
a.add(card(420, 112, 356, 140, "같은 클래스에 생긴 메서드", LAM, "purple", hl=(1, 2)), show=[1])
a.add(card(420, 266, 356, 102, "만들어지지 않은 것", ["Tiny$1.class 같은 구현 클래스 파일", "→ 없어요"], "gray"), show=[1])
a.add(note(["몸체는 private static 메서드로, 람다 자리에는 invokedynamic 한 줄", "캡처한 base는 lambda$main$0의 앞쪽 매개변수(11-04). 부트스트랩 정보에 '어떤 인터페이스를 무엇으로 구현할지'가 적혀 있어요."]), show=[1])

# ② 첫 실행 → 부트스트랩
a.add(strip("처음 실행: JVM이 invokedynamic을 만남 — 이 호출 지점은 아직 연결 안 됨"), show=[2])
a.add(card(24, 112, 300, 160, "호출 지점 (연결 전)", ["invokedynamic apply(int)", "  → ?", "", "대상: 없음"], "blue", hl=(1,)), show=[2])
a.add(card(400, 112, 376, 256, "부트스트랩 메서드 호출", ["LambdaMetafactory.metafactory(", "  caller              = Tiny의 Lookup,", "  interfaceMethodName = \"apply\",",
                                                        "  factoryType         = (int)Function,", "  interfaceMethodType = (Object)Object,", "  implementation      = Tiny.lambda$main$0,",
                                                        "  dynamicMethodType   = (Integer)Integer )"], "orange", size=11.5, hl=(5,)), show=[2])
a.add(arrow(324, 160, 400, 160, "orange"), show=[2])
a.add(note(["JVM은 이 호출 지점에 대해 부트스트랩 메서드를 딱 한 번 불러요", "\"Tiny의 권한(Lookup)으로, Function의 apply를 lambda$main$0으로 구현해 줘\"라는 부탁이에요."], "yellow"), show=[2])

# ③ 숨은 클래스 생성
HID = ["final class Tiny$$Lambda implements Function {", "  private final int arg$1;          // 캡처한 base", "  private Tiny$$Lambda(int a) { arg$1 = a; }",
       "  public Object apply(Object x) {", "    return Tiny.lambda$main$0(arg$1, (Integer) x);", "  }", "}"]
a.add(strip("LambdaMetafactory: 바이트코드를 직접 만들어 숨은 클래스로 정의(defineHiddenClass와 같은 내부 경로)"), show=[3])
a.add(card(24, 112, 752, 196, "실행 중에 만든 숨은 클래스 (덤프해서 javap로 본 모양)", HID, "green", size=12, hl=(1, 4)), show=[3])
a.add(a.text(40, 334, "이름 Tiny$$Lambda/0x…  ·  이름으로 못 찾음(Class.forName 실패)  ·  Tiny의 nestmate → private 메서드 직접 호출".replace(" ", NB), size=11.5, color=SUB), show=[3])
a.add(note(["캡처한 값은 final 필드, apply는 형변환 후 lambda$main$0을 불러요", "JDK 25는 이 바이트코드를 java.lang.classfile API로 만들어요. 클래스 파일이 디스크에 생기지는 않아요."], "green"), show=[3])

# ④ 호출 지점 연결
a.add(strip("metafactory가 돌려준 것: ConstantCallSite(target = Tiny$$Lambda의 생성자)"), show=[4])
a.add(card(24, 112, 300, 160, "호출 지점 (연결됨, 영구)", ["invokedynamic apply(int)", "  → new Tiny$$Lambda(int)", "", "다시 바뀌지 않아요"], "blue", hl=(1,)), show=[4])
a.add(card(420, 112, 356, 160, "숨은 클래스", ["Tiny$$Lambda", "  arg$1 : int", "  apply(Object)"], "green"), show=[4])
a.add(arrow(324, 180, 420, 180, "green"), show=[4])
a.add(note(["호출 지점에 '이 생성자를 부르면 된다'는 연결이 박혀요", "캡처가 없는 람다라면 객체를 미리 하나 만들어 두고, 그 객체를 늘 돌려주는 상수로 연결해요."]), show=[4])

# ⑤ 실행
a.add(strip("add = new Tiny$$Lambda(10);   add.apply(5)   →   Tiny.lambda$main$0(10, 5)   →   15"), show=[5])
a.add(card(24, 112, 230, 140, "main 프레임", ["base = 10", "add  = ●"], "blue"), show=[5])
a.add(card(290, 112, 220, 140, "람다 객체", ["Tiny$$Lambda", "  arg$1 = 10"], "green", hl=(1,)), show=[5])
a.add(card(546, 112, 230, 140, "실제 일하는 곳", ["lambda$main$0(10, 5)", "  return 5 + 10"], "purple", hl=(0,)), show=[5])
a.add(arrow(254, 175, 290, 175, "blue") + arrow(510, 175, 546, 175, "purple"), show=[5])
a.add(a.text(400, 300, "apply(5) → 15", size=18, mono=True, weight="700", anchor="middle", color=C["green"][0]), show=[5])
a.add(note(["람다 객체는 '캡처 값 + lambda$ 메서드로 가는 길'만 가진 얇은 껍데기예요", "JIT가 이 껍데기를 걷어내고 lambda$main$0을 호출 지점에 바로 끼워 넣기(인라인)도 해요(17장)."]), show=[5])

# ⑥ 두 번째부터
a.add(strip("같은 호출 지점을 다시 실행 — 부트스트랩도, 클래스 생성도 없어요"), show=[6])
a.add(card(24, 112, 360, 200, "실습 ④ (JDK 25, 이 컴퓨터)", ["프로그램의 첫 람다     약 7~13 ms", "새 호출 지점 첫 평가   약 0.8~2 ms", "같은 지점 2번째부터    약 0.1~0.4 μs"], "orange", size=12.5, hl=(2,)), show=[6])
a.add(card(400, 112, 376, 200, "캡처 유무에 따라", ["캡처 없음: 미리 만든 객체 1개를", "           늘 돌려줌 (11-04 ⑦: 1000번 → 1개)", "캡처 있음: 평가마다 new", "           (1000번 → 1000개)"], "blue", size=12), show=[6])
a.add(note(["비싼 건 '처음 한 번' — 기반 시설 준비와 호출 지점마다의 클래스 생성", "그래서 람다가 아주 많은 프로그램은 시작이 느려질 수 있어요(⑦). 반복 실행 비용은 일반 메서드 호출과 같아요."], "yellow"), show=[6])

# ⑦ 익명 클래스와 비교
a.add(strip("같은 일 300개: () -> i  vs  new IntSupplier() { … }   (실습 ⑦, gen.py)"), show=[7])
a.add(card(24, 112, 370, 256, "익명 클래스 300개", ["컴파일: 클래스 파일 301개, 144 KB", "실행: 클래스 로더가 파일을 읽어 로드", "처음 만들기 약 27~38 ms", "", "AOT 캐시를 쓰면 약 0.2~2 ms"], "gray", size=12.5), show=[7])
a.add(card(406, 112, 370, 256, "람다 300개", ["컴파일: 클래스 파일 1개, 31 KB", "실행: 호출 지점 300개를 처음마다 연결", "처음 만들기 약 85~120 ms", "", "AOT 캐시를 쓰면 약 0.2~0.8 ms"], "green", size=12.5, hl=(2,)), show=[7])
a.add(note(["람다는 배포물이 작지만, 첫 실행 때 연결 비용을 내요", "JDK 25의 AOT 캐시(-XX:AOTCacheOutput)로 훈련 실행을 해 두면 그 비용이 거의 사라졌어요(실습 ⑦)."]), show=[7])

# ⑧ 요약
SX, SY, SW_, SH = 24, 60, 752, 410
sm = a.rect(SX, SY, SW_, SH, C["green"][1], C["green"][0], rx=12, sw=1.5)
sm += a.text(SX + SW_ / 2, SY + 40, "다섯 줄 요약", size=16, weight="700", anchor="middle")
LINES = [("javac: 몸체 → private lambda$ 메서드, 자리 → invokedynamic", "구현 클래스 파일은 만들지 않음"),
         ("첫 실행: JVM이 LambdaMetafactory.metafactory를 부름", "부트스트랩 정보에 인터페이스·구현 메서드·타입이 적혀 있음"),
         ("LMF가 숨은 클래스(Tiny$$Lambda/0x…)를 실행 중에 생성", "캡처 값은 final 필드, apply → lambda$ 메서드"),
         ("호출 지점은 영구 연결 — 두 번째부터 거의 공짜", "캡처 없으면 객체 하나 재사용, 있으면 평가마다 new"),
         ("번역 전략을 JVM이 고를 수 있게 남겨 둔 설계", "재컴파일 없이 더 나은 구현으로 바꿀 수 있어요")]
for k, (h1, h2) in enumerate(LINES):
    yy = SY + 86 + k * 64
    sm += a.rect(SX + 36, yy - 18, 30, 30, "#FFFFFF", C["green"][0], rx=15, sw=1.5)
    sm += a.text(SX + 51, yy + 2, str(k + 1), size=13, weight="700", anchor="middle", color=C["green"][0])
    sm += a.text(SX + 84, yy, h1, size=13.5, weight="700")
    sm += a.text(SX + 84, yy + 22, h2.replace(" ", NB), size=12, color=SUB)
a.add(sm, show=[8])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("11-06_indy.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
