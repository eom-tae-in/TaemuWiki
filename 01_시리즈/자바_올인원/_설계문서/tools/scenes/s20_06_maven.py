"""20-06 Maven 핵심 — 유효 POM, 생명주기와 플러그인 바인딩, 가장 가까운 버전 규칙, 관리·제외, 범위 전파"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "단계는 비어 있고, 버전은 가까운 쪽이 이겨요", "Maven 생명주기와 의존성 조정",
         "Maven의 POM은 슈퍼 POM과 부모 POM을 합쳐 유효 POM이 돼요. 실측으로 groupId는 부모에게서, packaging은 jar, 빌드 폴더는 target으로 채워졌어요. "
         "기본 생명주기는 validate부터 deploy까지 23단계인데 jar 패키징에서 플러그인이 붙은 단계는 8개뿐이고, mvn package는 앞 단계를 모두 차례로 실행해요. "
         "플러그인이 없으면 Maven 자체는 아무것도 못 해서, 오프라인 compile은 maven-resources-plugin을 못 받아 실패했어요. "
         "의존성 버전이 충돌하면 그래프에서 가장 가까운 것이 이겨요. lib-a를 거친 money 1.0(깊이 2)이 lib-b와 lib-c를 거친 money 2.0(깊이 3)을 이겼어요. "
         "깊이가 같으면 먼저 선언한 것, 직접 선언하면 그것이 이기고, dependencyManagement와 exclusion으로 고칠 수 있어요. test 범위 아래의 의존성은 test가 되고, provided와 optional은 전이되지 않아요.",
         scenes=[(4.8, "① POM과 유효 POM"),
                 (5.4, "② 생명주기: mvn package가 하는 일"),
                 (4.6, "③ 단계는 빈 자리, 일은 플러그인이"),
                 (5.4, "④ 의존성 그래프와 '가장 가까운 것'"),
                 (5.0, "⑤ 깊이가 같으면 먼저, 직접 선언은 항상"),
                 (5.2, "⑥ 고치는 법: 관리와 제외"),
                 (5.6, "⑦ 범위는 어떻게 전파되나 (요약)")])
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


def mono(x, y, s, size=11.5, color=TEXT, weight=None, anchor="start"):
    return a.text(x, y, s.replace(" ", NB), size=size, mono=True, color=color, weight=weight, anchor=anchor)


def code_box(x, y, w, h, title, lines, show, col="blue", hl=None, hlcol="yellow", lh=19, size=10.6):
    line, fill = C[col]
    out = a.rect(x, y, w, h, "#FFFFFF", line, rx=8, sw=1.3) + a.text(x + 12, y + 20, title, size=11, weight="700", color=line)
    for k, s in enumerate(lines):
        yy = y + 42 + k * lh
        if hl and k in hl:
            out += a.rect(x + 6, yy - 14, w - 12, lh - 1, C[hlcol][1], C[hlcol][0], rx=4, sw=1)
        out += mono(x + 14, yy, s, size=size, color=MUTED if s.strip().startswith("<!--") or s.strip().startswith("#") else TEXT)
    a.add(out, show=show)


def node(x, y, w, label, col, show, sub=None, dash=None, strike=False):
    line, fill = C[col]
    out = a.rect(x, y, w, 30, fill, line, rx=7, sw=1.4, dash=dash) + a.text(x + w / 2, y + 20, label, size=11.2, anchor="middle", mono=True, weight="700", color=TEXT if not strike else MUTED)
    if strike:
        out += f'<line x1="{x + 8}" y1="{y + 15}" x2="{x + w - 8}" y2="{y + 15}" stroke="{C["red"][0]}" stroke-width="1.8"/>'
    if sub:
        out += a.text(x + w / 2, y + 44, sub, size=9.8, anchor="middle", color=SUB)
    a.add(out, show=show)


def edge(x1, y1, x2, y2, show, col="gray", dash=None):
    a.add(a.arrow(x1, y1, x2, y2, col, sw=1.6, dash=dash), show=show)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# 장면 1: POM과 유효 POM
code_box(44, 118, 300, 200, "order/pom.xml (내가 쓴 것)", ["<parent>company-parent:7</parent>", "<artifactId>order-service</artifactId>",
                                                       "<version>1.3.0-SNAPSHOT</version>", "<properties>", "  money.version = 2.1", "</properties>",
                                                       "<dependency>money</dependency>", "<!-- 버전·범위 안 적음 -->"], [1], "blue", hl=[6])
for k, (t, col, sub) in enumerate([("슈퍼 POM (Maven 안)", "gray", "central 저장소 · target/ · src/main/java"),
                                    ("company-parent:7", "purple", "groupId · java.version=25 · money 관리 ${money.version}"),
                                    ("order-service", "blue", "artifactId · version · money.version=2.1")]):
    y = 118 + k * 62
    line, fill = C[col]
    a.add(a.rect(364, y, 392, 50, fill, line, rx=8, sw=1.3) + a.text(378, y + 21, t, size=11.5, weight="700", color=line) + a.text(378, y + 40, sub, size=10.2, color=SUB), show=[1])
    if k < 2:
        a.add(a.arrow(560, y + 50, 560, y + 62, "gray", sw=1.4), show=[1])
a.add(a.rect(44, 330, 712, 52, C["green"][1], C["green"][0], rx=8, sw=1.4)
      + mono(58, 352, "유효 POM: com.acme:order-service:1.3.0-SNAPSHOT · packaging jar · money:2.1:compile", size=10.8, weight="700")
      + mono(58, 372, "         target/classes · src/main/java · central(스냅숏 X)   ← 실측 maven-model-builder", size=10.4, color=SUB), show=[1])
strip("mvn help:effective-pom   ← 실제로 쓰이는 POM", [1])
note(["Maven이 읽는 건 내가 쓴 POM이 아니라 '슈퍼 POM + 부모 + 나'를 합친 유효 POM이에요.",
      "자식의 money.version=2.1이 부모의 관리 버전 ${money.version}에 들어가 money:2.1이 됐어요.",
      "빌드 폴더·소스 폴더·중앙 저장소 같은 '관례'는 전부 슈퍼 POM에서 와요(설정보다 관례)."], [1], "blue")

# 장면 2: 생명주기
PH = ["validate", "initialize", "gen-sources", "proc-sources", "gen-resources", "proc-resources", "compile", "proc-classes",
      "gen-test-src", "proc-test-src", "gen-test-res", "proc-test-res", "test-compile", "proc-test-cls", "test", "prepare-pkg",
      "package", "pre-int-test", "int-test", "post-int-test", "verify", "install", "deploy"]
BOUND = {5: "resources", 6: "compiler:compile", 11: "testResources", 12: "compiler:testCompile", 14: "surefire:test", 16: "jar:jar", 21: "install", 22: "deploy"}
for i, p in enumerate(PH):
    col_i, row = i % 6, i // 6
    x, y = 44 + col_i * 119.5, 122 + row * 64
    done = i <= 16
    colr = ("green" if i in BOUND else "gray") if done else "gray"
    line, fill = C[colr]
    out = a.rect(x, y, 114, 28, fill if done else "#FFFFFF", line, rx=6, sw=1.2, dash=None if done else "3 3")
    out += a.text(x + 3, y - 3, str(i + 1), size=12, color=MUTED, weight="700")
    out += a.text(x + 57, y + 18.5, p, size=12, anchor="middle", color=TEXT if done else MUTED, mono=True)
    if i in BOUND:
        out += a.text(x + 57, y + 42, BOUND[i], size=12, anchor="middle", color=C["green"][0] if done else MUTED, weight="700")
    a.add(out, show=[2])
a.add(a.text(44, 384, "초록 = mvn package가 실행하는 단계 중 플러그인이 붙은 곳 · 점선 = package 뒤라 실행 안 됨", size=10.6, color=SUB), show=[2])
strip("mvn package  =  validate → … → compile → … → test → … → package", [2], size=11.6)
note(["단계(phase)를 하나 부르면 그 앞의 단계가 모두 순서대로 실행돼요. package는 17번째라 1~17번이 돌아요.",
      "기본 생명주기는 23단계, jar 패키징에서 플러그인이 붙은 단계는 8개뿐이에요(실측, maven-core 설정).",
      "clean·site는 별도 생명주기라 mvn clean package는 두 생명주기를 이어서 실행해요."], [2], "green")

# 장면 3: 플러그인
a.add(a.rect(44, 122, 330, 120, C["gray"][1], C["gray"][0], rx=10, sw=1.3) + a.text(60, 146, "Maven 코어", size=12.5, weight="700", color=C["gray"][0])
      + a.text(60, 170, "POM 읽기 · 유효 POM · 의존성 그래프", size=11, color=TEXT) + a.text(60, 192, "생명주기 순서 · 플러그인 내려받아 실행", size=11, color=TEXT)
      + a.text(60, 222, "컴파일? 테스트? JAR? → 직접 안 함", size=11, color=C["red"][0], weight="700"), show=[3])
for k, (g, phase) in enumerate([("resources:resources", "process-resources"), ("compiler:compile", "compile"), ("surefire:test", "test"), ("jar:jar", "package")]):
    y = 122 + k * 32
    node(400, y, 170, g, "purple", [3])
    a.add(a.text(582, y + 20, "← " + phase, size=10.6, color=SUB), show=[3])
a.add(mono(44, 272, "$ mvn -o validate   → BUILD SUCCESS (0.20 s)   ← 플러그인이 붙은 단계가 없음", size=10.6, color=C["green"][0], weight="700")
      + mono(44, 296, "$ mvn -o compile    → BUILD FAILURE", size=10.6, color=C["red"][0], weight="700")
      + mono(44, 318, "  [ERROR] Plugin …maven-resources-plugin:3.3.1 … could not be resolved:", size=10.2, color=MUTED)
      + mono(44, 338, "  Cannot access central … in offline mode and the artifact … has not been downloaded", size=10.2, color=MUTED)
      + a.text(44, 368, "실측: 비어 있는 로컬 저장소 + 오프라인", size=10.6, color=SUB), show=[3])
strip("단계(phase) ← 바인딩 → 플러그인의 골(goal)", [3])
note(["Maven 코어는 '언제 무엇을 부를지'만 알아요. 컴파일·테스트·JAR 만들기는 모두 플러그인이 해요.",
      "그래서 첫 빌드 때 플러그인을 내려받고, 오프라인에서 받아 둔 게 없으면 compile부터 실패해요(실측).",
      "플러그인 버전을 POM에 고정하지 않으면 Maven 버전에 따라 기본 버전이 바뀌어요(이 Maven은 compiler 3.13.0)."], [3], "purple")

# 장면 4: 그래프와 가장 가까운 것
node(330, 120, 140, "app", "blue", [4, 5])
node(150, 186, 140, "lib-a:1.0", "orange", [4])
node(510, 186, 140, "lib-b:1.0", "orange", [4])
node(150, 254, 140, "money:1.0", "green", [4], sub="깊이 2 → 이김")
node(510, 254, 140, "lib-c:1.0", "orange", [4])
node(510, 320, 140, "money:2.0", "red", [4], sub="깊이 3 → 생략", strike=True)
edge(370, 150, 230, 186, [4]); edge(430, 150, 570, 186, [4])
edge(220, 216, 220, 254, [4]); edge(580, 216, 580, 254, [4]); edge(580, 284, 580, 320, [4])
a.add(a.text(44, 317, "mvn dependency:tree -Dverbose", size=10.6, color=MUTED, mono=True)
      + mono(44, 334.5, "lib-a:1.0", size=10.4) + mono(44, 352, "  money:1.0", size=10.4, color=C["green"][0], weight="700")
      + mono(44, 369.5, "lib-b:1.0 → lib-c:1.0", size=10.4) + mono(44, 386, "  money:2.0 (생략 — 1.0과 충돌)", size=10.4, color=C["red"][0]), show=[4])
strip("같은 라이브러리가 여러 경로로 오면 → 그래프에서 가장 가까운 것", [4], size=12)
note(["Maven은 '가장 높은 버전'이 아니라 '루트에서 가장 가까운 버전'을 골라요(nearest wins). 실측 money 1.0.",
      "더 새 버전(2.0)이 필요한 lib-c는 실행 중에 NoSuchMethodError를 낼 수 있어요(20-02).",
      "Gradle은 반대로 가장 높은 버전을 골라요(20-07). 같은 의존성이 도구에 따라 다르게 풀려요."], [4], "red")

# 장면 5: 같은 깊이 / 직접 선언
node(70, 186, 130, "lib-a:1.0", "orange", [5])
node(230, 186, 130, "lib-d:1.0", "orange", [5])
node(70, 254, 130, "money:1.0", "green", [5], sub="먼저 선언")
node(230, 254, 130, "money:2.0", "red", [5], sub="생략", strike=True)
edge(360, 150, 135, 186, [5]); edge(380, 150, 295, 186, [5]); edge(135, 216, 135, 254, [5]); edge(295, 216, 295, 254, [5])
a.add(a.rect(420, 186, 336, 110, "#FFFFFF", C["gray"][0], rx=8, sw=1.2) + a.text(434, 208, "순서만 바꾸면 (lib-d, lib-a)", size=11, weight="700", color=TEXT)
      + mono(434, 232, "lib-d → money:2.0   ← 이김", size=10.4, color=C["green"][0], weight="700") + mono(434, 252, "lib-a → money:1.0   (생략)", size=10.4, color=C["red"][0])
      + a.text(434, 280, "POM의 줄 순서가 실행 결과를 바꿔요", size=10.4, color=SUB), show=[5])
a.add(a.rect(420, 304, 336, 72, C["blue"][1], C["blue"][0], rx=8, sw=1.2) + a.text(434, 326, "직접 선언은 깊이 1 — 항상 이김", size=11, weight="700", color=C["blue"][0])
      + mono(434, 350, "money:2.0 직접 + lib-a(→1.0) → 2.0", size=10.4), show=[5])
strip("깊이가 같으면 POM에 먼저 선언된 쪽 (실측 ⓑ·ⓑ')", [5])
note(["깊이가 같은 두 경로가 부딪히면 <dependencies>에 먼저 적힌 쪽이 이겨요. 줄 순서가 곧 규칙이에요.",
      "직접 선언한 의존성은 깊이 1이라 어떤 전이 의존성보다 가까워요. 그래서 '직접 적어서 이기게 하기'가 흔한 처방이에요.",
      "하지만 쓰지도 않는 라이브러리를 버전 고정용으로 직접 적는 건 의도가 드러나지 않아요. 다음 장면의 관리가 더 나아요."], [5], "blue")

# 장면 6: 관리·제외
code_box(44, 118, 340, 150, "dependencyManagement", ["<dependencyManagement>", "  money : 2.0", "</dependencyManagement>", "<!-- 그래프 어디서 오든 2.0으로 -->"],
         [6], "purple", hl=[1])
a.add(mono(60, 238, "lib-a → money:2.0 (원래 1.0 → 관리로 2.0)", size=10.4, color=C["green"][0], weight="700"), show=[6])
code_box(404, 118, 352, 150, "exclusion", ["<dependency> lib-a", "  <exclusions> money </exclusions>", "</dependency>", "<!-- 이 경로에서만 끊기 -->"],
         [6], "orange", hl=[1])
a.add(mono(420, 238, "lib-a (money 없음) · lib-c → money:2.0", size=10.4, color=C["green"][0], weight="700"), show=[6])
a.add(a.text(44, 300, "관리(BOM 포함)는 '버전을 정하는 곳'을 한 군데로 모아요 — 부모 POM이나 BOM에 두는 게 보통(20-08)", size=11, color=TEXT)
      + a.text(44, 324, "제외는 특정 경로의 의존성을 끊어요 — 같은 라이브러리의 다른 이름(옛 그룹 ID)을 걸러낼 때도", size=11, color=TEXT)
      + a.text(44, 352, "실측: maven-resolver로 같은 그래프를 다시 해석(ⓓ·ⓔ)", size=10.4, color=SUB), show=[6])
strip("고치는 법: 버전은 관리로, 경로는 제외로", [6])
note(["dependencyManagement는 의존성을 추가하지 않아요. '등장하면 이 버전으로'라는 규칙만 둬요.",
      "그래서 부모 POM·BOM에 회사 전체의 버전을 모아 두고, 각 프로젝트는 버전 없이 의존성만 적어요(장면 1의 money).",
      "제외는 경로 하나를 끊는 거라, 남은 다른 경로가 그 라이브러리를 다시 데려올 수 있어요(실측 ⓔ: lib-c 경로의 2.0)."], [6], "purple")

# 장면 7: 범위 전파
HDR = ["내 의존성 ↓ / 그 의존성 →", "compile", "provided", "runtime", "test"]
ROWS = [("compile", ["compile", "—", "runtime", "—"]), ("provided", ["provided", "—", "provided", "—"]),
        ("runtime", ["runtime", "—", "runtime", "—"]), ("test", ["test", "—", "test", "—"])]
x0, y0 = 44, 122
ws = [200, 120, 120, 120, 120]
out = ""
xx = x0
for k, h in enumerate(HDR):
    out += a.rect(xx, y0, ws[k] - 4, 28, C["purple"][1], C["purple"][0], rx=5, sw=1) + a.text(xx + (ws[k] - 4) / 2, y0 + 19, h, size=10.4, anchor="middle", weight="700", color=TEXT)
    xx += ws[k]
for r, (sc, cells) in enumerate(ROWS):
    y = y0 + 34 + r * 32
    xx = x0
    out += a.rect(xx, y, ws[0] - 4, 26, "#FFFFFF", C["gray"][0], rx=5, sw=1) + a.text(xx + 12, y + 18, sc, size=10.6, mono=True, weight="700")
    xx += ws[0]
    for k, cval in enumerate(cells):
        col = "gray" if cval == "—" else ("green" if cval == sc or (sc == "compile" and cval == "runtime") else "blue")
        line, fill = C[col]
        out += a.rect(xx, y, ws[k + 1] - 4, 26, fill, line, rx=5, sw=1) + a.text(xx + (ws[k + 1] - 4) / 2, y + 18, cval, size=10.4, anchor="middle", mono=True, color=TEXT if cval != "—" else MUTED)
        xx += ws[k + 1]
a.add(out, show=[7])
a.add(a.text(44, 290, "— = 전이되지 않음 · optional 의존성도 전이되지 않음(실측 ⓕ: web-lib의 servlet-api·pdf-engine)", size=10.6, color=SUB)
      + a.text(44, 314, "실측 ⓕ: test-kit(test) → assert-core(compile) = test", size=10.6, color=C["green"][0], weight="700")
      + a.text(44, 344, "import 범위는 dependencyManagement 안에서만 — BOM을 가져오는 특별한 범위(20-08)", size=10.6, color=TEXT)
      + a.text(44, 368, "system 범위는 로컬 파일 경로를 직접 가리키는 옛 방식 — 쓰지 마세요", size=10.6, color=TEXT), show=[7])
strip("범위 = 어느 클래스 경로(컴파일·테스트·실행)에 들어가나 + 전이되나", [7], size=11.8)
note(["요약: 유효 POM이 모든 것을 정하고, 생명주기 단계는 빈 자리이며 일은 플러그인이 해요.",
      "버전 충돌은 '가장 가까운 것 → 먼저 선언한 것'으로 풀리고, 관리·제외·직접 선언으로 고쳐요.",
      "provided(서버가 줌)·test·optional은 전이되지 않아 남의 클래스 경로를 더럽히지 않아요."], [7], "green")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "20-06_maven.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
