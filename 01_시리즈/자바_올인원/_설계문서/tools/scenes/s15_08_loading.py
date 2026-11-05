"""15-08 클래스 로딩 과정 — 로딩 → 링킹(검증·준비·해석) → 초기화"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = "\u00a0"
a = Anim(W, H, "클래스가 쓸 수 있게 되기까지", "Loading · Linking · Initialization",
         "클래스는 처음 필요할 때 로딩돼요. 클래스 로더가 바이트를 찾아 읽고 해석해 메서드 영역에 클래스 구조를, 힙에 Class 객체를 만들어요. 부모 클래스와 인터페이스가 먼저 로딩돼요. "
         "링킹은 세 단계예요. 검증은 바이트코드가 안전한지 확인하고(이때 다른 클래스를 로딩하기도 해요), 준비는 static 필드 자리를 만들어 0이나 null로 채우고, "
         "해석은 상수 풀의 이름 참조를 실제 위치로 바꾸는데 HotSpot은 그 명령을 처음 실행할 때 해요. "
         "초기화는 static 초기값과 static 블록(<clinit>)을 실행하는 단계로, 부모 클래스와 default 메서드가 있는 인터페이스가 먼저 초기화돼요. "
         "초기화는 클래스마다 잠금으로 한 번만 일어나고, 두 클래스가 서로의 초기화를 기다리면 교착에 빠져요. AOT 캐시는 로딩·링킹 결과를 저장해 시작을 3배 빠르게 했어요.",
         scenes=[(4.6, "① 다섯 단계: 로딩 → 검증 → 준비 → 해석 → 초기화"),
                 (4.6, "② 로딩: 바이트를 읽어 클래스 구조와 Class 객체를 — 부모가 먼저"),
                 (4.6, "③ 검증: 안전한 바이트코드인가 — 필요하면 다른 클래스를 미리 로딩"),
                 (4.2, "④ 준비: static 필드 자리를 만들고 0·null로"),
                 (4.6, "⑤ 해석: 이름 참조를 실제 위치로 — 그 줄을 처음 실행할 때"),
                 (4.8, "⑥ 초기화: <clinit> 실행 — 부모 → default 있는 인터페이스 → 자신"),
                 (4.6, "⑦ 초기화 잠금: 한 번만 — 서로 기다리면 교착"),
                 (4.6, "⑧ AOT 캐시: 로딩·링킹 결과를 저장해 두기")])

ALL = list(range(1, 9))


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

# ── 상단 단계 띠 ────────────────────────────────────────────────────
ST = [("로딩", "purple"), ("검증", "blue"), ("준비", "blue"), ("해석", "blue"), ("초기화", "green")]
SX = [44, 188, 332, 476, 620]
for k, (nm, col) in enumerate(ST):
    line, fill = C[col]
    a.add(a.rect(SX[k], 128, 136, 34, fill, line, rx=8, sw=1.5) + a.text(SX[k] + 68, 150, nm, size=13, anchor="middle", weight="700", color=line), show=ALL[:7])
    if k < 4:
        a.add(a.arrow(SX[k] + 137, 145, SX[k + 1] - 2, 145, "gray", sw=1.6), show=ALL[:7])
a.add(a.path_arrow("M 188 124 L 188 116 L 612 116 L 612 124", "blue", sw=1.4) + a.text(400, 113, "링킹", size=11, anchor="middle", weight="700", color=C["blue"][0]), show=ALL[:7])
HL = {2: 0, 3: 1, 4: 2, 5: 3, 6: 4, 7: 4}
for sc, k in HL.items():
    a.add(a.rect(SX[k] - 4, 124, 144, 42, "none", C["yellow"][0], rx=10, sw=3.2), show=[sc])

# ── ① 개요 ──────────────────────────────────────────────────────────
WHEN = ["처음 필요할 때", "초기화 전에", "검증 뒤", "명령 처음 실행 때", "처음 '사용'할 때"]
for k, w in enumerate(WHEN):
    a.add(a.text(SX[k] + 68, 184, w, size=10.8, anchor="middle", color=SUB), show=[1])
a.add(a.rect(44, 204, 712, 172, "#FFFFFF", C["gray"][0], rx=8, sw=1.2)
      + a.text(60, 228, "실측 (-Xlog:class+load,class+init) — class Sub extends Base implements I, J", size=11.8, weight="700", color=TEXT)
      + a.text(60, 254, "1) Class.forName(\"L$Sub\", false, …) → 로딩만: L$I, L$J, L$Base, L$Sub", size=11.3, mono=True, color=SUB)
      + a.text(60, 278, "2) new Sub()  → 검증: Base, I, J, Sub", size=11.3, mono=True, color=SUB)
      + a.text(60, 302, "              → 초기화: Base → J → Sub      (I는 안 함!)".replace(" ", NB), size=11.3, mono=True, color=SUB)
      + a.text(60, 326, "3) I.X 읽기    → 초기화: I", size=11.3, mono=True, color=SUB)
      + a.text(60, 356, "단계마다 일어나는 시점이 달라요 — 로딩됐다고 초기화된 게 아니에요.", size=11.5, weight="700", color=C["green"][0]), show=[1])
strip("javap 없이도 보여요:  java -Xlog:class+load,class+init -cp . L", [1])
note(["JVMS 5장이 정한 순서예요. 로딩과 링킹의 정확한 시점은 구현에 맡기지만, 초기화 시점은 엄격하게 정해져 있어요.",
      "HotSpot은 가능한 한 늦게(lazily) 해요. 로딩은 처음 필요할 때, 검증은 초기화 직전, 해석은 그 명령을 처음 실행할 때예요.",
      "그래서 '클래스가 있는가'에 관한 오류가 생각보다 늦게, 엉뚱한 곳에서 나요(③, ⑤)."], [1])

# ── ② 로딩 ──────────────────────────────────────────────────────────
a.add(a.rect(44, 180, 150, 60, C["gray"][1], C["gray"][0], rx=8, sw=1.3) + a.text(119, 204, "app.jar", size=12, anchor="middle", weight="700", color=MUTED, mono=True)
      + a.text(119, 224, "L$Sub.class 바이트", size=10.5, anchor="middle", color=MUTED), show=[2])
a.add(a.arrow(196, 210, 246, 210, "purple", sw=2) + a.rect(250, 186, 140, 48, C["purple"][1], C["purple"][0], rx=8, sw=1.5)
      + a.text(320, 206, "클래스 로더", size=12, anchor="middle", weight="700", color=C["purple"][0]) + a.text(320, 224, "찾기 · 읽기 · 해석", size=10.5, anchor="middle", color=SUB), show=[2])
a.add(a.arrow(392, 200, 452, 190, "purple", sw=2) + a.arrow(392, 220, 452, 262, "orange", sw=2), show=[2])
a.add(a.rect(456, 170, 290, 46, C["purple"][1], C["purple"][0], rx=8, sw=1.5) + a.text(601, 190, "메서드 영역(Metaspace): 클래스 구조", size=11.5, anchor="middle", weight="700", color=C["purple"][0])
      + a.text(601, 207, "필드·메서드·상수 풀·vtable", size=10.5, anchor="middle", color=SUB), show=[2])
a.add(a.rect(456, 240, 290, 46, C["orange"][1], C["orange"][0], rx=8, sw=1.5) + a.text(601, 260, "힙: java.lang.Class 객체", size=11.5, anchor="middle", weight="700", color=C["orange"][0])
      + a.text(601, 277, "리플렉션의 입구 · static 필드의 자리", size=10.5, anchor="middle", color=SUB), show=[2])
a.add(a.text(60, 316, "로딩 순서(실측):", size=11.5, weight="700", color=TEXT)
      + a.badge(180, 302, "L$I", "blue", 11) + a.badge(232, 302, "L$J", "blue", 11) + a.badge(284, 302, "L$Base", "blue", 11) + a.badge(366, 302, "L$Sub", "purple", 11)
      + a.text(60, 352, "Sub를 정의하려면 부모와 인터페이스가 먼저 있어야 해요 → 위쪽부터 로딩", size=11.3, color=SUB), show=[2])
strip("Class.forName(\"L$Sub\", false, loader)  — 로딩만, 초기화는 하지 않음", [2])
note(["로딩은 '바이트 → JVM 안의 클래스'예요. 바이트는 JAR·디렉터리·CDS 아카이브·네트워크·직접 만든 배열 어디서든 와요.",
      "파일 형식이 틀리면 ClassFormatError, 버전이 높으면 UnsupportedClassVersionError가 여기서 나요(15-02, 15-03).",
      "누가 어떤 순서로 찾는지(부트스트랩 → 플랫폼 → 앱)는 다음 노트예요(15-09)."], [2])

# ── ③ 검증 ──────────────────────────────────────────────────────────
a.add(a.rect(44, 180, 340, 196, "#FFFFFF", C["gray"][0], rx=8, sw=1.2)
      + a.text(58, 204, "검증기가 확인하는 것", size=12, weight="700", color=TEXT)
      + a.text(58, 230, "· 스택이 넘치거나 모자라지 않는가", size=11.3, color=SUB)
      + a.text(58, 252, "· 명령에 맞는 타입이 스택에 있는가", size=11.3, color=SUB)
      + a.text(58, 274, "· 초기화 안 된 변수를 읽지 않는가", size=11.3, color=SUB)
      + a.text(58, 296, "· 분기점마다 타입 상태가 맞는가(StackMapTable)", size=11.3, color=SUB)
      + a.text(58, 330, "통과하면 실행 중에는 다시 검사하지 않아요", size=11.3, weight="700", color=C["green"][0])
      + a.text(58, 352, "(15-04의 VerifyError 두 가지)", size=11, color=MUTED), show=[3])
a.add(a.rect(400, 180, 356, 196, C["red"][1], C["red"][0], rx=8, sw=1.2)
      + a.text(414, 204, "검증이 다른 클래스를 로딩하는 경우", size=12, weight="700", color=C["red"][0])
      + a.text(414, 230, "static Base asBase(boolean b) {", size=11, mono=True, color=TEXT)
      + a.text(414, 248, "    if (b) return new Gone();   // Gone extends Base".replace(" ", NB), size=11, mono=True, color=TEXT)
      + a.text(414, 266, "    return null; }".replace(" ", NB), size=11, mono=True, color=TEXT)
      + a.text(414, 294, "Gone.class를 지우고 asBase(false)만 불러도", size=11.3, color=SUB)
      + a.text(414, 316, "→ NoClassDefFoundError: Gone", size=11.5, weight="700", mono=True, color=C["red"][0])
      + a.text(414, 342, "'Gone이 정말 Base의 하위인가'를 확인하려고", size=11, color=SUB)
      + a.text(414, 360, "검증기가 Gone을 로딩하려다 실패", size=11, color=SUB), show=[3])
strip("실행하지도 않을 줄 때문에 클래스 전체가 쓸 수 없게 될 수 있어요", [3])
note(["검증은 클래스를 처음 초기화하기 직전에 일어나요(실측: new Sub() 때 Base·I·J·Sub 순서로).",
      "반환 타입이 Object였다면 확인할 게 없어 Gone을 로딩하지 않았을 거예요(⑤의 Lazy). 타입 관계를 확인해야 할 때만 미리 로딩해요.",
      "JDK 클래스는 CDS 아카이브에 '검증된 채로' 들어 있어 이 비용이 거의 없어요."], [3], "red")

# ── ④ 준비 ──────────────────────────────────────────────────────────
a.add(a.rect(44, 184, 330, 170, "#FFFFFF", C["gray"][0], rx=8, sw=1.2)
      + a.text(58, 208, "class Config {", size=11.8, mono=True, color=TEXT)
      + a.text(58, 230, "  static int count = 100;".replace(" ", NB), size=11.8, mono=True, color=TEXT)
      + a.text(58, 252, "  static String name = \"앱\";".replace(" ", NB), size=11.8, mono=True, color=TEXT)
      + a.text(58, 274, "  static final int MAX = 10;   // 상수".replace(" ", NB), size=11.8, mono=True, color=TEXT)
      + a.text(58, 296, "  static { count += 1; }".replace(" ", NB), size=11.8, mono=True, color=TEXT)
      + a.text(58, 318, "}", size=11.8, mono=True, color=TEXT), show=[4])
for k, (nm, v, col) in enumerate([("count", "0", "blue"), ("name", "null", "blue"), ("MAX", "0 → 10*", "gray")]):
    y = 196 + k * 52
    line, fill = C[col]
    a.add(a.rect(420, y, 320, 40, fill, line, rx=6, sw=1.3) + a.text(436, y + 26, nm, size=12.5, mono=True, weight="700", color=TEXT)
          + a.text(724, y + 26, v, size=13, anchor="end", mono=True, weight="700", color=line), show=[4])
a.add(a.arrow(376, 270, 414, 270, "blue", sw=2) + a.text(420, 360, "* 상수는 ConstantValue 속성의 값을 초기화 첫머리에 채워요(JVMS 5.5)", size=10.5, color=MUTED), show=[4])
strip("준비 = static 필드 자리 만들기 + 기본값(0, false, null) — 내가 쓴 값은 아직", [4])
note(["준비 단계에서는 어떤 코드도 실행되지 않아요. 자리만 만들고 기본값으로 채워요. 100과 \"앱\"은 ⑥의 초기화에서 들어가요.",
      "그래서 초기화 도중 다른 클래스가 이 클래스를 거꾸로 읽으면, 아직 기본값인 0이나 null을 보게 돼요(04-06의 퍼즐).",
      "HotSpot에서 이 자리는 힙의 Class 객체 안에 있어요(04-05)."], [4])

# ── ⑤ 해석 ──────────────────────────────────────────────────────────
a.add(a.rect(44, 184, 330, 190, C["purple"][1], C["purple"][0], rx=8, sw=1.3)
      + a.text(58, 208, "상수 풀 (해석 전)", size=12, weight="700", color=C["purple"][0])
      + a.text(58, 236, "#21 Methodref  GoneToo.\"<init>\":()V", size=11, mono=True, color=TEXT)
      + a.text(58, 258, "#23 Class      GoneToo", size=11, mono=True, color=TEXT)
      + a.text(58, 290, "그냥 이름(기호)일 뿐 —", size=11.3, color=SUB)
      + a.text(58, 312, "가리키는 클래스가 없어도 아무 일 없음", size=11.3, color=SUB)
      + a.text(58, 346, "new GoneToo()를 처음 실행하는 순간 → 찾기", size=11.3, weight="700", color=C["purple"][0]), show=[5])
a.add(a.rect(400, 184, 356, 190, "#FFFFFF", C["gray"][0], rx=8, sw=1.2)
      + a.text(414, 208, "static Object asObject(boolean b) {", size=11, mono=True, color=TEXT)
      + a.text(414, 226, "    if (b) return new GoneToo(); return \"없음\"; }".replace(" ", NB), size=11, mono=True, color=TEXT)
      + a.text(414, 260, "asObject(false) → 없음", size=11.8, mono=True, weight="700", color=C["green"][0])
      + a.text(414, 286, "asObject(true)  → NoClassDefFoundError: GoneToo", size=11.3, mono=True, weight="700", color=C["red"][0])
      + a.text(414, 320, "같은 클래스 파일, 같은 메서드인데", size=11.3, color=SUB)
      + a.text(414, 342, "실행한 줄에 따라 결과가 달라요", size=11.3, color=SUB), show=[5])
strip("해석 = 기호 참조(이름) → 직접 참조(실제 위치), HotSpot은 처음 실행할 때 한 번", [5])
note(["한 번 해석한 결과는 상수 풀 캐시에 남아 다시 찾지 않아요(15-06). 실패한 해석도 기억해서, 다음에도 같은 오류를 던져요.",
      "그래서 테스트에서 지나가지 않은 경로가 운영에서 처음 실행될 때 NoClassDefFoundError가 날 수 있어요.",
      "명세는 '미리 다 해석하기'도 허용하지만, 오류는 그 참조를 쓰는 지점에서 던지도록 정해 둬요(JVMS 5.4.3)."], [5])

# ── ⑥ 초기화 ────────────────────────────────────────────────────────
a.add(a.rect(44, 184, 330, 190, "#FFFFFF", C["gray"][0], rx=8, sw=1.2)
      + a.text(58, 208, "초기화를 일으키는 '처음 사용'", size=12, weight="700", color=TEXT)
      + a.text(58, 234, "· new, static 메서드 호출", size=11.3, color=SUB)
      + a.text(58, 256, "· 상수가 아닌 static 필드 읽기·쓰기", size=11.3, color=SUB)
      + a.text(58, 278, "· 하위 클래스의 초기화(부모 먼저)", size=11.3, color=SUB)
      + a.text(58, 300, "· Class.forName(이름), 리플렉션, main 클래스", size=11.3, color=SUB)
      + a.text(58, 330, "일으키지 않는 것: 상수 읽기, 배열 만들기,", size=11.3, color=MUTED)
      + a.text(58, 352, "X.class, forName(이름, false, …)", size=11.3, color=MUTED), show=[6])
ORDER = [("Base", "부모 클래스", "green"), ("J", "default 메서드가 있는 인터페이스", "green"), ("Sub", "자신", "green"), ("I", "추상 메서드만 — 건너뜀", "gray")]
for k, (nm, why, col) in enumerate(ORDER):
    y = 188 + k * 46
    line, fill = C[col]
    a.add(a.rect(400, y, 356, 38, fill, line, rx=6, sw=1.3) + a.text(416, y + 25, f"{k + 1 if k < 3 else '-'}  {nm}", size=12.5, mono=True, weight="700", color=line)
          + a.text(740, y + 25, why, size=11, anchor="end", color=SUB), show=[6])
strip("new Sub() → <clinit> 실행 순서: Base → J → Sub · I.X를 읽을 때에야 I", [6])
note(["초기화 = 컴파일러가 static 초기값과 static 블록을 모아 만든 <clinit>을 실행하는 것이에요(04-05).",
      "인터페이스는 하위 클래스가 초기화돼도 보통 초기화되지 않아요. default 메서드가 있으면 그 인터페이스는 먼저 초기화돼요(JVMS 5.5).",
      "실측 로그의 번호(317 → 478)는 그사이 문자열 연결 준비로 JDK 클래스 160개가 초기화됐다는 뜻이에요(15-07)."], [6], "green")

# ── ⑦ 초기화 잠금과 교착 ────────────────────────────────────────────
for k, (t, own, wait) in enumerate([("init-A", "A의 <clinit> 실행 중", "B를 기다림"), ("init-B", "B의 <clinit> 실행 중", "A를 기다림")]):
    y = 190 + k * 92
    a.add(a.rect(44, y, 330, 76, C["blue"][1], C["blue"][0], rx=8, sw=1.4)
          + a.text(58, y + 24, f"스레드 {t}", size=12.5, weight="700", color=C["blue"][0])
          + a.text(58, y + 46, own, size=11.3, color=TEXT) + a.text(58, y + 66, "→ " + wait, size=11.3, weight="700", color=C["red"][0]), show=[7])
a.add(a.path_arrow("M 374 218 C 394 240, 394 290, 374 310", "red", sw=2) + a.path_arrow("M 374 300 C 400 280, 400 240, 376 224", "red", sw=2), show=[7])
a.add(a.rect(420, 186, 336, 188, "#FFFFFF", C["red"][0], rx=8, sw=1.3)
      + a.text(434, 208, "jcmd Thread.print (실측)", size=12, weight="700", color=C["red"][0])
      + a.text(434, 234, "\"init-A\" … in Object.wait()", size=10.8, mono=True, color=TEXT)
      + a.text(434, 252, "  java.lang.Thread.State: RUNNABLE".replace(" ", NB), size=10.8, mono=True, color=TEXT)
      + a.text(434, 270, "  at Dead$A.<clinit>(Dead.java:2)".replace(" ", NB), size=10.8, mono=True, color=TEXT)
      + a.text(434, 288, "  - waiting on the Class".replace(" ", NB), size=10.8, mono=True, color=C["red"][0])
      + a.text(434, 304, "    initialization monitor for Dead$B".replace(" ", NB), size=10.8, mono=True, color=C["red"][0])
      + a.text(434, 334, "상태는 RUNNABLE, 교착 보고 없음,", size=11.3, color=SUB)
      + a.text(434, 354, "findDeadlockedThreads() = null", size=11.3, mono=True, color=SUB), show=[7])
strip("class A { static { … B.Y … } }   class B { static { … A.X … } }   + 스레드 두 개", [7], size=11.8)
note(["클래스마다 초기화 잠금이 있어서 <clinit>은 정확히 한 번, 한 스레드에서만 실행되고 다른 스레드는 기다려요.",
      "두 클래스가 서로의 초기화를 기다리면 영원히 멈춰요. 그런데 상태는 RUNNABLE이고 JVM의 교착 탐지에도 안 잡혀요(14-21).",
      "덤프에서 'waiting on the Class initialization monitor'를 찾으세요. static 초기화에서 다른 클래스를 건드리지 않는 게 예방법이에요."], [7], "red")

# ── ⑧ AOT 캐시 ──────────────────────────────────────────────────────
rows = [("기본", 328, "blue"), ("검증 끄기(진단용)", 330, "gray"), ("JDK CDS도 끄기", 338, "gray"), ("AOT 캐시 사용", 106, "green")]
a.add(a.text(52, 134, "작은 클래스 2,000개를 로딩·초기화하는 시간 (새 JVM, 3번 중 가운데)", size=12, weight="700", color=TEXT), show=[8])
for k, (nm, ms, col) in enumerate(rows):
    y = 156 + k * 50
    line, fill = C[col]
    w = ms / 340 * 420
    a.add(a.text(52, y + 24, nm, size=12, weight="700", color=TEXT) + a.rect(220, y + 6, w, 28, fill, line, rx=4, sw=1.3)
          + a.text(228 + w, y + 25, f"{ms} ms", size=12, weight="700", color=line), show=[8])
a.add(a.text(52, 372, "java -XX:AOTCacheOutput=app.aot -cp app.jar Main  (학습 실행 한 번) → java -XX:AOTCache=app.aot …", size=11, mono=True, color=SUB), show=[8])
strip("자바 24·25: AOT 캐시 = 로딩·링킹(+프로파일) 결과를 파일로 저장 (JEP 483·514·515)", [8], size=11.8)
note(["매번 하는 일(바이트 읽기·해석·검증·링킹)을 한 번 해 두고 저장하니 328 ms가 106 ms가 됐어요. 캐시 파일은 15 MiB였어요.",
      "JDK 클래스는 이미 기본 CDS 아카이브로 같은 혜택을 받고 있어요. AOT 캐시는 그걸 내 앱의 클래스까지 넓힌 거예요.",
      "검증을 끄는 건 차이도 작고 안전하지 않아요. 시작 시간이 중요하면 AOT 캐시를 쓰세요(17장)."], [8], "green")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "15-08_loading.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
