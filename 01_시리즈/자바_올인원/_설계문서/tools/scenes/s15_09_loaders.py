"""15-09 클래스 로더 계층과 부모 위임 — 세 로더, 위임 순서, 모듈 지름길, 격리, 가시성, SPI, 톰캣"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "누가 클래스를 올리나", "Class Loaders · Parent Delegation",
         "자바에는 내장 클래스 로더가 셋 있어요. 부트스트랩 로더는 java.base 같은 핵심 모듈을, 플랫폼 로더는 java.sql 같은 모듈을, 앱 로더는 클래스패스의 내 코드를 올려요. "
         "로더는 클래스를 찾을 때 먼저 부모에게 물어요. 부모가 못 찾을 때만 직접 찾아요. 그래서 String 같은 핵심 클래스는 누가 요청해도 부트스트랩 로더가 올린 하나뿐이고, java로 시작하는 이름은 다른 로더가 정의할 수 없어요. "
         "자바 9부터는 이름 있는 모듈의 패키지를 표로 찾아가서, 부모가 자식 로더에게 넘기기도 해요. "
         "같은 이름이라도 로더가 다르면 다른 클래스라서, 웹앱마다 다른 버전의 라이브러리를 쓸 수 있지만 서로 형변환은 안 돼요. "
         "자식은 부모의 클래스를 보지만 부모는 자식의 클래스를 못 봐서, JDBC 같은 SPI는 스레드 컨텍스트 로더로 구현체를 찾아요. 톰캣은 웹앱 로더가 자기 폴더를 먼저 보게 위임 순서를 바꿔요.",
         scenes=[(4.6, "① 내장 로더 셋: 부트스트랩 · 플랫폼 · 앱"),
                 (4.8, "② 부모 위임: 먼저 부모에게 묻고, 못 찾으면 내가"),
                 (4.4, "③ 왜 위임하나: 핵심 클래스는 하나뿐, 위조 불가"),
                 (4.6, "④ 자바 9+: 패키지 → 모듈 → 로더로 바로"),
                 (4.6, "⑤ 이름이 같아도 로더가 다르면 다른 클래스"),
                 (4.4, "⑥ 가시성: 자식은 부모를 보고, 부모는 자식을 못 본다"),
                 (4.8, "⑦ SPI: 부모가 자식의 구현체를 찾는 법 — TCCL"),
                 (4.8, "⑧ 톰캣: 웹앱 로더는 자기 것부터 (자식 먼저)")])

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


def mono(x, y, s, size=11, color=TEXT, weight=None):
    return a.text(x, y, s.replace(" ", NB), size=size, mono=True, color=color, weight=weight)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# ── 공통 나무: 부트스트랩 / 플랫폼 / 앱 (+ 사용자 로더) ─────────────
TREE = [("부트스트랩 로더", "자바에서는 null", "purple", 124), ("플랫폼 로더", "platform", "blue", 192), ("앱(시스템) 로더", "app", "green", 260)]
for nm, sub, col, y in TREE:
    line, fill = C[col]
    a.add(a.rect(52, y, 270, 44, fill, line, rx=8, sw=1.5) + a.text(66, y + 27, nm, size=13, weight="700", color=line), show=[1, 2, 6])
    a.add(a.text(308, y + 27, sub, size=11, anchor="end", mono=True, color=SUB), show=[1, 6])
for y in (192, 260):
    a.add(a.arrow(187, y, 187, y - 22, "gray", sw=1.6) + a.text(196, y - 8, "부모", size=10, color=MUTED), show=[1, 2, 6])
for k, nm in enumerate(["webapp-A", "webapp-B"]):
    x = 52 + k * 142
    line, fill = C["orange"]
    a.add(a.rect(x, 330, 128, 40, fill, line, rx=8, sw=1.5) + a.text(x + 64, 355, nm, size=12, anchor="middle", mono=True, weight="700", color=line), show=[1, 6] if k == 0 else [1])
    a.add(a.arrow(x + 64, 330, x + 64 + (70 - k * 142) * 0.25, 306, "gray", sw=1.6), show=[1, 6] if k == 0 else [1])

# ── ① 내장 로더 셋 ─────────────────────────────────────────────────
DESC = [(124, "java.base 등 모듈 21개", "String · Object · Logger"),
        (192, "java.sql·java.net.http 등 21개", "Connection · HttpClient"),
        (260, "클래스패스(내 코드·라이브러리)", "+ jdk.compiler 등 JDK 도구 모듈 19개"),
        (330, "직접 만든 로더(URLClassLoader 등)", "플러그인 · 웹앱 · 핫 리로드")]
for y, l1, l2 in DESC:
    a.add(a.text(350, y + 18, l1, size=12, weight="700", color=TEXT) + a.text(350, y + 37, l2, size=11.2, color=SUB), show=[1])
strip("LoaderDemo.class.getClassLoader() → app → platform → bootstrap(null)", [1])
note(["실측: String·Logger는 부트스트랩(null), Connection·HttpClient는 플랫폼, 내 클래스는 앱 로더가 올렸어요.",
      "부트스트랩 로더는 JVM(C++) 안에 있어서 자바 객체가 없어요. 그래서 getClassLoader()가 null이에요.",
      "로더는 '부모'를 하나씩 가져요. 상속 관계가 아니라 '먼저 물어볼 상대'예요(②)."], [1])

# ── ② 부모 위임 ────────────────────────────────────────────────────
for (x, y, s) in [(268, 268, "①"), (268, 200, "②"), (268, 132, "③"), (240, 200, "④"), (240, 268, "⑤")]:
    a.add(a.rect(x, y, 24, 24, C["yellow"][1], C["yellow"][0], rx=12, sw=1.4) + a.text(x + 12, y + 17, s, size=12, anchor="middle", weight="700"), show=[2])
a.add(a.rect(48, 256, 278, 52, "none", C["green"][0], rx=10, sw=3), show=[2])
STEPS = [("①", "app: 이미 올렸나? (findLoadedClass) → 아니요", TEXT), ("②", "부모(platform)에게: loadClass(\"com.shop.Order\")", TEXT),
         ("③", "부모의 부모(bootstrap): java.base 등에 없음", MUTED), ("④", "platform: 내 모듈에도 없음 → 못 찾음", MUTED),
         ("⑤", "app: 그제야 클래스패스에서 찾음(findClass)", C["green"][0])]
for k, (n, s, col) in enumerate(STEPS):
    a.add(a.text(350, 146 + k * 44, n, size=13, weight="700", color=C["yellow"][0]) + a.text(374, 146 + k * 44, s, size=11.4, color=col, weight="700" if k == 4 else None), show=[2])
a.add(a.text(374, 368, "→ defineClass로 정의, 다음부터는 ①에서 바로", size=11.2, color=SUB), show=[2])
strip("loadClass(이름): 이미 있나 → 부모에게 먼저 → 부모가 못 찾으면 내가 findClass", [2], size=12)
note(["ClassLoader.loadClass가 정한 순서예요(자바 1.2). 직접 로더를 만들 때는 보통 findClass만 바꿔서 이 순서를 지켜요.",
      "부모가 찾으면 그 클래스의 '정의한 로더'는 부모예요. 요청한 로더가 아니라요(정의한 로더 vs 시작한 로더).",
      "실측: 이미 정의된 클래스 찾기 113 ns, 부모까지 올라가야 하는 ArrayList 470~500 ns, 없는 클래스 7 µs."], [2])

# ── ③ 왜 위임하나 ───────────────────────────────────────────────────
a.add(a.rect(44, 124, 340, 252, C["green"][1], C["green"][0], rx=8, sw=1.3)
      + a.text(58, 148, "표준 위임: 누가 요청해도", size=12.5, weight="700", color=C["green"][0])
      + a.text(58, 172, "java.lang.String은 부트스트랩이 올린 하나", size=11.4, color=TEXT)
      + mono(58, 206, "ClassLoader l2 = new URLClassLoader(")
      + mono(58, 224, "    \"L2\", here, null);   // 부모 = 부트스트랩")
      + mono(58, 248, "l2.loadClass(\"java.lang.String\")")
      + mono(58, 266, "    == String.class   → true", weight="700", color=C["green"][0])
      + a.text(58, 304, "앱이 가져온 JAR 안에 java/lang/String.class가", size=11.2, color=SUB)
      + a.text(58, 324, "있어도 쓰이지 않아요 — 부모가 먼저 찾으니까요.", size=11.2, color=SUB)
      + a.text(58, 356, "(퀴즈 2에서 직접 확인)", size=11, color=MUTED), show=[3])
a.add(a.rect(400, 124, 356, 252, C["red"][1], C["red"][0], rx=8, sw=1.3)
      + a.text(414, 148, "위임을 아예 안 하는 로더로", size=12.5, weight="700", color=C["red"][0])
      + a.text(414, 172, "가짜 java/lang/String.class를 직접 정의하면?", size=11.4, color=TEXT)
      + mono(414, 206, "new ChildFirst(\"evil\", EVIL, false)")
      + mono(414, 224, "    .loadClass(\"java.lang.String\")")
      + mono(414, 258, "→ java.lang.SecurityException:", weight="700", color=C["red"][0])
      + mono(414, 276, "  Prohibited package name: java.lang", weight="700", color=C["red"][0])
      + a.text(414, 314, "java.로 시작하는 클래스는 부트스트랩·플랫폼", size=11.2, color=SUB)
      + a.text(414, 334, "로더만 정의할 수 있어요(defineClass가 거절).", size=11.2, color=SUB)
      + a.text(414, 356, "위임을 깨도 핵심 클래스는 지켜져요.", size=11.2, weight="700", color=TEXT), show=[3])
strip("위임의 목적: 핵심 클래스의 유일성 + 위조 방지 + 한 번 올린 클래스의 재사용", [3], size=12)
note(["String이 로더마다 따로 있다면 String을 주고받는 모든 코드가 깨질 거예요. 위임은 '같은 이름 = 같은 클래스'를 위쪽에서 보장해요.",
      "자바 9부터는 모듈 시스템도 지켜요. java.base의 패키지를 다른 모듈이 나눠 가질 수 없어요(분할 패키지 금지).",
      "JDK 클래스를 꼭 바꿔야 하면 --patch-module을 써요. 자바 8의 -Xbootclasspath/p는 없어졌어요(실측: 시작 실패)."], [3], "red")

# ── ④ 자바 9+ 모듈 지름길 ───────────────────────────────────────────
a.add(a.text(52, 134, "부팅 모듈 층의 '패키지 → 모듈 → 로더' 표 (일부)", size=12, weight="700", color=TEXT), show=[4])
ROWS = [("java.lang", "java.base", "bootstrap", "purple"), ("java.sql", "java.sql", "platform", "blue"),
        ("com.sun.tools.javac", "jdk.compiler", "app", "green"), ("com.shop (클래스패스)", "이름 없는 모듈", "app", "green")]
for k, (pk, md, ld, col) in enumerate(ROWS):
    y = 148 + k * 40
    line, fill = C[col]
    a.add(a.rect(52, y, 400, 32, "#FFFFFF", "#D6D2C8", rx=6, sw=1.1) + mono(64, y + 21, pk, size=11.2)
          + a.text(250, y + 21, md, size=11.2, mono=True, color=SUB) + a.rect(372, y + 5, 72, 22, fill, line, rx=11, sw=1.2)
          + a.text(408, y + 20, ld, size=10.5, anchor="middle", mono=True, weight="700", color=line), show=[4])
a.add(a.text(52, 330, "이름 있는 모듈의 패키지면 표에서 로더를 찾아 그 로더에게 바로 넘겨요.", size=11.3, color=SUB)
      + a.text(52, 352, "표에 없을 때(클래스패스)만 옛날처럼 부모에게 물어요.", size=11.3, color=SUB), show=[4])
a.add(a.rect(470, 148, 286, 224, C["yellow"][1], C["yellow"][0], rx=8, sw=1.3)
      + a.text(484, 172, "실측: 부모가 자식에게 넘긴다", size=12.5, weight="700", color=TEXT)
      + mono(484, 202, "platform.loadClass(", size=10.8)
      + mono(484, 220, "  \"com.sun.tools.javac.Main\")", size=10.8)
      + mono(484, 246, "→ 정의한 로더: app", size=11.4, weight="700", color=C["green"][0])
      + a.text(484, 282, "jdk.compiler는 앱 로더의 모듈이라", size=11, color=SUB)
      + a.text(484, 302, "플랫폼 로더가 아래로 넘겼어요.", size=11, color=SUB)
      + a.text(484, 334, "'부모 위임'은 자바 9부터", size=11, weight="700", color=TEXT)
      + a.text(484, 354, "'모듈 위임 + 부모 위임'이에요.", size=11, weight="700", color=TEXT), show=[4])
strip("자바 9: 확장 로더 → 플랫폼 로더, 앱 로더는 더 이상 URLClassLoader가 아님", [4], size=12)
note(["실측: 부팅 모듈 61개 = 부트스트랩 21 + 플랫폼 21 + 앱 19. 보안에 민감하지 않은 모듈은 부트스트랩에서 플랫폼으로 내려갔어요.",
      "(URLClassLoader) ClassLoader.getSystemClassLoader()는 자바 9부터 ClassCastException이에요. 옛 라이브러리가 자주 깨진 곳이에요.",
      "-Djava.ext.dirs도 없어져서, 주면 JVM이 시작하지 않아요(실측: 'is not supported. Use -classpath instead.')."], [4])

# ── ⑤ 같은 이름, 다른 클래스 ────────────────────────────────────────
LIBS = [("app", "app", "0", "green"), ("webapp-A", "1.0", "2", "orange"), ("webapp-B", "2.0", "1", "orange")]
for k, (ld, ver, cnt, col) in enumerate(LIBS):
    x = 52 + k * 238
    line, fill = C[col]
    a.add(a.rect(x, 124, 222, 108, fill, line, rx=8, sw=1.5)
          + a.text(x + 14, 148, "class Lib", size=13, mono=True, weight="700", color=TEXT)
          + a.text(x + 208, 148, ld, size=11, mono=True, anchor="end", weight="700", color=line)
          + a.text(x + 14, 176, f"version() = \"{ver}\"", size=11.4, mono=True, color=SUB)
          + a.text(x + 14, 200, f"static count = {cnt}", size=11.4, mono=True, color=SUB)
          + a.text(x + 14, 222, "정의한 로더: " + ld, size=10.8, color=MUTED), show=[5])
a.add(a.text(52, 260, "Lib(webapp-A) == Lib(webapp-B) → false · == Lib(app) → false   (클래스 = 이름 + 정의한 로더)", size=11.4, weight="700", color=TEXT), show=[5])
a.add(a.rect(52, 274, 704, 102, C["red"][1], C["red"][0], rx=8, sw=1.3)
      + mono(66, 298, "Lib l = (Lib) webapp-A의 Lib 객체;   // 코드의 Lib는 app의 Lib", size=11.2)
      + mono(66, 324, "→ ClassCastException: class Lib cannot be cast to class Lib", size=11.2, weight="700", color=C["red"][0])
      + mono(66, 344, "  (Lib is in unnamed module of loader 'webapp-A' @764c12b6;", size=11, color=C["red"][0])
      + mono(66, 362, "   Lib is in unnamed module of loader 'app')", size=11, color=C["red"][0]), show=[5])
strip("자식 먼저 로더 webapp-A·webapp-B가 각자 폴더의 Lib를 올림 — 한 JVM에 세 개의 Lib", [5], size=12)
note(["같은 이름의 클래스가 버전 1.0·2.0으로 동시에 살아 있어요. static 카운터도 따로예요(실측 2 · 1 · 0).",
      "이게 웹앱·플러그인 격리의 원리이자, 'X cannot be cast to class X' 오류의 정체예요. 오류 메시지가 로더 이름을 알려 줘요.",
      "로더에 이름을 붙이면(URLClassLoader(\"webapp-A\", …)) 메시지와 스택 트레이스에서 바로 구별돼요."], [5], "red")

# ── ⑥ 가시성 ───────────────────────────────────────────────────────
a.add(a.path_arrow("M 52 352 C 30 346, 30 292, 48 284", "green", sw=2.6) + a.text(30, 324, "✓", size=15, weight="700", color=C["green"][0]), show=[6])
a.add(a.path_arrow("M 322 290 C 342 330, 270 352, 186 352", "red", sw=2.2, dash="5 4")
      + a.text(326, 342, "✕", size=16, weight="700", color=C["red"][0]), show=[6])
a.add(a.rect(350, 124, 406, 118, C["green"][1], C["green"][0], rx=8, sw=1.3)
      + a.text(364, 148, "자식 → 부모: 보여요", size=12.5, weight="700", color=C["green"][0])
      + mono(364, 174, "class PluginA implements Api  // webapp-A", size=11)
      + mono(364, 194, "Api api = (Api) pluginA객체;   // app에서", size=11)
      + mono(364, 218, "→ \"A가 쓰는 Lib 1.0\" · Api의 로더 app", size=11.2, weight="700", color=C["green"][0]), show=[6])
a.add(a.rect(350, 254, 406, 122, C["red"][1], C["red"][0], rx=8, sw=1.3)
      + a.text(364, 278, "부모 → 자식: 안 보여요", size=12.5, weight="700", color=C["red"][0])
      + mono(364, 304, "Class.forName(\"PluginA\")       // app에서", size=11)
      + mono(364, 328, "→ ClassNotFoundException: PluginA", size=11.2, weight="700", color=C["red"][0])
      + a.text(364, 356, "app 로더는 webapp-A의 폴더를 몰라요", size=11.2, color=SUB), show=[6])
strip("클래스가 다른 클래스를 참조하면, 그 클래스를 '정의한 로더'가 찾아요", [6])
note(["PluginA 안의 Lib·Api 참조는 PluginA를 정의한 webapp-A가 풀어요. 위로 위임하니 Api(app)도 보이고, 자기 폴더의 Lib 1.0도 보여요.",
      "반대로 app 로더는 부모 쪽만 볼 수 있어서 webapp-A의 클래스를 찾지 못해요.",
      "공통 인터페이스(Api)를 부모 쪽에 두고 구현만 자식에 두는 게 플러그인 구조의 기본이에요."], [6])

# ── ⑦ SPI와 TCCL ──────────────────────────────────────────────────
for nm, sub, col, y in [("플랫폼 로더", "java.sql.DriverManager", "blue", 124), ("앱 로더", "Api, Host", "green", 202), ("webapp-A", "PluginA · META-INF/services/Api", "orange", 280)]:
    line, fill = C[col]
    a.add(a.rect(52, y, 270, 54, fill, line, rx=8, sw=1.5) + a.text(66, y + 23, nm, size=12.5, weight="700", color=line)
          + a.text(66, y + 42, sub, size=10.8, mono=True, color=SUB), show=[7])
a.add(a.arrow(187, 202, 187, 182, "gray", sw=1.6) + a.arrow(187, 280, 187, 260, "gray", sw=1.6), show=[7])
a.add(a.path_arrow("M 324 160 C 344 210, 344 270, 326 304", "red", sw=2, dash="5 4") + a.text(336, 240, "✕", size=15, weight="700", color=C["red"][0]), show=[7])
a.add(a.path_arrow("M 60 182 C 30 230, 30 300, 52 322", "yellow", sw=2.6) + a.text(28, 372, "TCCL", size=11, weight="700", color=C["yellow"][0]), show=[7])
a.add(a.rect(350, 124, 406, 252, "#FFFFFF", C["gray"][0], rx=8, sw=1.2)
      + a.text(364, 148, "ServiceLoader는 어느 로더에서 찾나 (실측)", size=12.3, weight="700", color=TEXT)
      + mono(364, 178, "load(Api)  [TCCL = app]", size=11)
      + mono(364, 196, "  → []", size=11.2, weight="700", color=C["red"][0])
      + mono(364, 224, "load(Api)  [TCCL = webapp-A]", size=11)
      + mono(364, 242, "  → [PluginA(webapp-A)]", size=11.2, weight="700", color=C["green"][0])
      + mono(364, 270, "load(Api, webapp-B)", size=11)
      + mono(364, 288, "  → [PluginB(webapp-B)]", size=11.2, weight="700", color=C["green"][0])
      + a.text(364, 322, "인자 하나짜리 load는 '스레드 컨텍스트", size=11.2, color=SUB)
      + a.text(364, 342, "클래스 로더(TCCL)'에서 구현체를 찾아요.", size=11.2, color=SUB)
      + a.text(364, 362, "부모가 자식을 보는 유일한 뒷문이에요.", size=11.2, weight="700", color=TEXT), show=[7])
strip("Thread.currentThread().setContextClassLoader(webappLoader) — 톰캣이 요청마다 해 주는 일", [7], size=11.8)
note(["DriverManager(플랫폼 로더)는 MySQL 드라이버(앱·웹앱 로더)를 볼 수 없어요. 위임 방향의 반대니까요.",
      "그래서 SPI 쪽 코드는 '지금 이 스레드가 쓰라고 정해 둔 로더'(TCCL)로 구현체를 찾아요. JDBC·JNDI·JAXP·로깅이 이 방식이에요.",
      "TCCL을 잘못 두면 '분명 JAR에 있는데 ServiceLoader가 못 찾는' 일이 생겨요. 실측에서 TCCL = app이면 빈 목록이었어요."], [7])

# ── ⑧ 톰캣 ────────────────────────────────────────────────────────
TOM = [("Bootstrap + Platform", "JDK", "purple", 120), ("System (app)", "bin/bootstrap.jar …", "green", 168), ("Common", "lib/*.jar (톰캣·Servlet API)", "blue", 216)]
for nm, sub, col, y in TOM:
    line, fill = C[col]
    a.add(a.rect(52, y, 270, 36, fill, line, rx=8, sw=1.4) + a.text(64, y + 23, nm, size=12, weight="700", color=line)
          + a.text(310, y + 23, sub, size=10, anchor="end", mono=True, color=SUB), show=[8])
for y in (168, 216):
    a.add(a.arrow(187, y, 187, y - 11, "gray", sw=1.5), show=[8])
for k, nm in enumerate(["webapp-A", "webapp-B"]):
    x = 52 + k * 142
    line, fill = C["orange"]
    a.add(a.rect(x, 272, 128, 46, fill, line, rx=8, sw=1.5) + a.text(x + 64, 292, nm, size=12, anchor="middle", mono=True, weight="700", color=line)
          + a.text(x + 64, 309, "WEB-INF/lib", size=10, anchor="middle", mono=True, color=SUB), show=[8])
    a.add(a.arrow(x + 64, 272, 187 + (k * 2 - 1) * 30, 253, "gray", sw=1.5), show=[8])
a.add(a.text(52, 344, "실측 스택 트레이스: 이름 있는 로더가 앞에 붙어요", size=11, color=SUB)
      + mono(52, 364, "webapp-A//Lib.boom(Lib.java:1)", size=11.2, weight="700", color=C["orange"][0]), show=[8])
a.add(a.rect(350, 124, 406, 252, C["orange"][1], C["orange"][0], rx=8, sw=1.3)
      + a.text(364, 148, "웹앱 로더가 찾는 순서 (기본값)", size=12.5, weight="700", color=C["orange"][0])
      + a.text(364, 176, "1. JVM 부트스트랩(java.* 등)   ← 언제나 먼저", size=11.3, color=TEXT)
      + a.text(364, 200, "2. /WEB-INF/classes             ← 자식 먼저!", size=11.3, weight="700", color=TEXT)
      + a.text(364, 224, "3. /WEB-INF/lib/*.jar", size=11.3, weight="700", color=TEXT)
      + a.text(364, 248, "4. System 로더", size=11.3, color=SUB)
      + a.text(364, 272, "5. Common 로더", size=11.3, color=SUB)
      + a.text(364, 306, "Servlet·JSP 등 톰캣이 구현하는 API는", size=11, color=SUB)
      + a.text(364, 326, "항상 부모 먼저(웹앱이 덮어쓰지 못하게).", size=11, color=SUB)
      + a.text(364, 356, "<Loader delegate=\"true\"/>면 표준 순서로", size=11, mono=True, color=MUTED), show=[8])
strip("웹앱마다 로더 하나: 같은 라이브러리의 다른 버전 · 재배포 때 로더째 버리기", [8], size=12)
note(["서블릿 명세가 권하는 대로 톰캣은 웹앱 클래스를 먼저 봐요. 그래서 웹앱 A는 Lib 1.0, B는 2.0을 한 JVM에서 써요(⑤).",
      "재배포는 그 웹앱의 로더를 버리고 새 로더로 다시 올리는 거예요. 옛 로더가 GC되지 않으면 메모리 누수예요(15-10).",
      "스프링 부트 실행 JAR, OSGi, IDE 플러그인, 하둡·스파크 작업도 모두 '로더 하나 = 격리 단위'를 써요."], [8], "yellow")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "15-09_loaders.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
