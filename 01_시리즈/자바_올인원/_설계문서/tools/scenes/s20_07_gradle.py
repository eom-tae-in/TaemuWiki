"""20-07 Gradle 핵심 — 세 단계와 태스크 그래프, UP-TO-DATE와 컴파일 회피, implementation vs api, 가장 높은 버전, 캐시"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "할 일만 하고, 버전은 높은 쪽", "Gradle 태스크 그래프와 의존성 해석",
         "Gradle은 설정 파일을 읽어(초기화) 빌드 스크립트를 실행해 태스크 그래프를 만들고(구성) 필요한 태스크만 실행해요(실행). "
         "실측으로 :app:build는 태스크 22개였어요. 입력과 출력이 그대로면 UP-TO-DATE로 건너뛰고, api 모듈의 private 메서드 몸통만 바꾸면 api만 다시 컴파일하고 "
         "core와 app은 건너뛰었어요(컴파일 회피). public 메서드를 추가하자 셋 다 다시 컴파일했어요. "
         "core가 api 모듈을 implementation으로 쓰면 app의 컴파일 클래스 경로에서 빠져 컴파일 오류가 났고, api로 바꾸자 통과했어요. "
         "버전 충돌은 가장 높은 버전이 이겨 money 1.0이 2.0으로 올라갔어요(Maven이면 1.0). strictly로 낮출 수 있고 failOnVersionConflict로 충돌을 오류로 만들 수 있어요. "
         "clean 뒤에도 빌드 캐시에서 컴파일 결과를 가져왔고, 구성 캐시는 저장에 3.2초, 재사용 때 1.6~1.9초였어요(이 작은 예제는 캐시 없이도 1.9~2.4초).",
         scenes=[(5.0, "① 세 단계와 태스크 그래프"),
                 (4.6, "② 입력·출력이 같으면 UP-TO-DATE"),
                 (5.4, "③ 컴파일 회피: ABI가 그대로면 건너뜀"),
                 (5.4, "④ implementation vs api"),
                 (5.4, "⑤ 충돌하면 가장 높은 버전"),
                 (5.0, "⑥ 고치는 법: strictly·제약·충돌 금지"),
                 (5.6, "⑦ 캐시와 데몬 (요약)")])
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


def task(x, y, w, label, col, show, sub=None, dash=None):
    line, fill = C[col]
    out = a.rect(x, y, w, 28, fill, line, rx=6, sw=1.3, dash=dash) + a.text(x + w / 2, y + 18.5, label, size=10.4, anchor="middle", mono=True, weight="700")
    if sub:
        out += a.text(x + w / 2, y + 42, sub, size=9.6, anchor="middle", color=line, weight="700")
    a.add(out, show=show)


def code_box(x, y, w, h, title, lines, show, col="blue", hl=None, hlcol="yellow", lh=19, size=10.6):
    line, fill = C[col]
    out = a.rect(x, y, w, h, "#FFFFFF", line, rx=8, sw=1.3) + a.text(x + 12, y + 20, title, size=11, weight="700", color=line)
    for k, s in enumerate(lines):
        yy = y + 42 + k * lh
        if hl and k in hl:
            out += a.rect(x + 6, yy - 14, w - 12, lh - 1, C[hlcol][1], C[hlcol][0], rx=4, sw=1)
        out += mono(x + 14, yy, s, size=size, color=MUTED if s.strip().startswith("//") else TEXT)
    a.add(out, show=show)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# 장면 1: 세 단계 + 그래프
for k, (t, d, col) in enumerate([("초기화", "settings.gradle.kts → 어떤 프로젝트들?", "gray"), ("구성", "build.gradle.kts 실행 → 태스크 그래프", "purple"), ("실행", "필요한 태스크만 순서대로", "green")]):
    x = 44 + k * 244
    line, fill = C[col]
    a.add(a.rect(x, 116, 228, 50, fill, line, rx=8, sw=1.3) + a.text(x + 12, 137, f"{k + 1}. {t}", size=12, weight="700", color=line) + a.text(x + 12, 156, d, size=10.2, color=SUB), show=[1])
    if k < 2:
        a.add(a.arrow(x + 228, 141, x + 244, 141, "gray", sw=1.5), show=[1])
G = [(":api:compileJava", 44, 186), (":api:jar", 44, 236), (":core:compileJava", 222, 186), (":core:jar", 222, 236),
     (":app:compileJava", 400, 186), (":app:jar", 400, 236), (":app:distZip", 578, 236), (":app:test", 578, 186), (":app:build", 578, 300)]
for nm, x, y in G:
    task(x, y, 160, nm, "blue" if "compile" in nm else "orange", [1])
for (x1, y1, x2, y2) in [(204, 200, 222, 200), (382, 200, 400, 200), (558, 200, 578, 200), (124, 214, 124, 236), (302, 214, 302, 236), (480, 214, 480, 236),
                         (560, 250, 578, 250), (658, 264, 658, 300)]:
    a.add(a.arrow(x1, y1, x2, y2, "gray", sw=1.3), show=[1])
a.add(a.path_arrow("M738,200 L756,200 L756,314 L738,314", "gray", sw=1.3), show=[1])
a.add(a.text(44, 340, "gradle :app:build --dry-run → 태스크 22개 (실측)", size=11, color=TEXT, weight="700")
      + a.text(44, 364, "첫 실행은 데몬 시작 + 빌드 스크립트(Kotlin) 컴파일로 9~24초, 그다음부터 약 2초", size=10.6, color=SUB), show=[1])
strip("gradle :app:build   ← 태스크를 부르면 그 태스크가 기대는 것들까지", [1], size=12)
note(["Maven의 고정된 생명주기와 달리, Gradle은 태스크들이 서로 기대는 그래프(DAG)를 그때그때 만들어요.",
      "그래서 :app:build를 부르면 app이 기대는 core·api의 컴파일과 jar까지 자동으로 따라와요.",
      "빌드 스크립트는 '설정'이 아니라 그래프를 만드는 '코드'예요(Kotlin 또는 Groovy)."], [1], "purple")

# 장면 2: UP-TO-DATE
task(44, 130, 200, ":api:compileJava", "blue", [2])
a.add(a.rect(270, 120, 486, 120, "#FFFFFF", C["gray"][0], rx=8, sw=1.2) + a.text(284, 142, "태스크의 지문(fingerprint)", size=11.5, weight="700", color=TEXT)
      + a.text(284, 166, "입력: 소스 파일 내용 · 컴파일 클래스 경로 · 컴파일러 옵션·버전", size=10.6, color=SUB)
      + a.text(284, 188, "출력: build/classes 의 파일들", size=10.6, color=SUB)
      + a.text(284, 216, "지난번과 같고 출력도 그대로 → 실행하지 않음", size=10.8, color=C["green"][0], weight="700"), show=[2])
a.add(mono(44, 270, "1회차  [:api 실행, :core 실행, :app 실행]                  6 executed", size=10.6)
      + mono(44, 294, "2회차  [:api UP-TO-DATE, :core UP-TO-DATE, :app UP-TO-DATE]  1 executed, 5 up-to-date", size=10.6, color=C["green"][0], weight="700")
      + a.text(44, 324, "남은 1개는 :app:run — 실행은 결과물이 아니라서 매번 해요", size=10.6, color=SUB)
      + a.text(44, 352, "실측: :app:run 1회차 4.4 s → 2회차 2.1 s (데몬이 이미 떠 있음)", size=10.6, color=SUB), show=[2])
strip("> Task :api:compileJava UP-TO-DATE", [2])
note(["Gradle은 태스크마다 입력·출력의 지문을 저장해요. 아무것도 안 바뀌면 그 태스크를 건너뛰어요.",
      "파일의 수정 시각이 아니라 '내용'으로 비교해서, 같은 내용으로 다시 저장해도 UP-TO-DATE예요.",
      "그래서 'clean 하고 빌드'는 Gradle에선 대개 낭비예요. 다음 장면은 더 똑똑한 건너뛰기예요."], [2], "green")

# 장면 3: 컴파일 회피
ROWS3 = [("3회차: api의 private vat() 몸통만 바꿈", [("api", "실행", "orange"), ("core", "UP-TO-DATE", "green"), ("app", "UP-TO-DATE", "green")]),
         ("4회차: api에 public label() 추가", [("api", "실행", "orange"), ("core", "실행", "orange"), ("app", "실행", "orange")])]
for r, (lab, cells) in enumerate(ROWS3):
    y = 124 + r * 96
    a.add(a.text(44, y + 14, lab, size=11.5, weight="700", color=TEXT), show=[3])
    for k, (m, res, col) in enumerate(cells):
        task(44 + k * 236, y + 26, 220, f":{m}:compileJava {res}", col, [3])
a.add(a.text(44, 330, "core·app의 컴파일 입력은 api의 '소스'가 아니라 api의 ABI(공개 시그니처)예요", size=11, color=TEXT, weight="700")
      + a.text(44, 354, "private 몸통은 ABI가 아니니 그대로 → 의존하는 모듈은 다시 컴파일할 필요가 없음", size=10.6, color=SUB)
      + a.text(44, 376, "실측: 3회차 3 executed, 3 up-to-date / 4회차 5 executed", size=10.6, color=SUB), show=[3])
strip("컴파일 회피(compile avoidance): 공개 API가 그대로면 아래층을 건너뜀", [3], size=11.8)
note(["Maven은 api가 바뀌면 그 모듈을 쓰는 모듈을 다시 컴파일해요. Gradle은 'api의 공개 API가 바뀌었나'를 따져요.",
      "모듈이 수십 개인 프로젝트에서 내부 구현만 고친 커밋은 그 모듈 하나만 다시 컴파일하게 돼요.",
      "다음 장면의 implementation이 공개 API의 범위를 좁혀 이 효과를 더 키워요."], [3], "orange")

# 장면 4: implementation vs api
for k, (title, decl, ok, cp) in enumerate([("core: implementation(project(\":api\"))", "api는 core의 '내부 사정'", False, "app 컴파일 경로: [core]"),
                                           ("core: api(project(\":api\"))", "api는 core의 공개 API의 일부", True, "app 컴파일 경로: [core, api]")]):
    x = 44 + k * 362
    col = "red" if not ok else "green"
    line, fill = C[col]
    a.add(a.rect(x, 118, 350, 172, "#FFFFFF", line, rx=8, sw=1.4) + mono(x + 12, 140, title, size=10.4, weight="700", color=line)
          + a.text(x + 12, 164, decl, size=10.6, color=SUB) + mono(x + 12, 192, cp, size=10.4) + mono(x + 12, 212, "app 실행 경로:   [core, api]", size=10.4)
          + a.text(x + 12, 246, "app의 import api.Item →", size=10.8, color=TEXT)
          + a.text(x + 12, 270, "error: package api does not exist" if not ok else "BUILD SUCCESSFUL", size=10.8, color=line, weight="700", mono=True), show=[4])
a.add(a.text(44, 318, "implementation = 내가 쓰지만 내 사용자는 몰라도 됨 → 사용자의 컴파일 경로에서 빠짐(실행 경로엔 있음)", size=10.8, color=TEXT)
      + a.text(44, 342, "api = 내 공개 메서드 시그니처에 그 타입이 나옴 → 사용자도 컴파일 때 알아야 함 (java-library 플러그인)", size=10.8, color=TEXT)
      + a.text(44, 368, "Maven의 compile 범위는 모두 api처럼 전이돼요 — Gradle은 기본을 좁게", size=10.6, color=SUB), show=[4])
strip("dependencies { implementation(...)  vs  api(...) }", [4])
note(["implementation으로 숨기면 사용자의 컴파일 경로가 짧아져 컴파일이 빠르고, 내부 라이브러리를 바꿔도 사용자가 다시 컴파일하지 않아요.",
      "대신 공개 API에 그 타입이 나오면 api로 올려야 해요(20-03의 requires transitive와 같은 발상).",
      "실측: implementation으로 바꾸자 app의 compileClasspath에서 api가 사라지고, runtimeClasspath엔 남았어요."], [4], "blue")

# 장면 5: 가장 높은 버전
a.add(a.rect(44, 118, 360, 200, "#FFFFFF", C["gray"][0], rx=8, sw=1.2) + a.text(58, 140, "gradle :app:dependencies (실측)", size=11, weight="700", color=TEXT)
      + mono(58, 166, "+--- com.acme:lib-a:1.0", size=10.4) + mono(58, 186, "|    \\--- com.acme:money:1.0 -> 2.0", size=10.4, color=C["orange"][0], weight="700")
      + mono(58, 206, "\\--- com.acme:lib-b:1.0", size=10.4) + mono(58, 226, "     \\--- com.acme:lib-c:1.0", size=10.4)
      + mono(58, 246, "          \\--- com.acme:money:2.0", size=10.4, color=C["green"][0], weight="700")
      + mono(58, 272, "Selection reasons:", size=12, color=MUTED) + mono(58, 290, " - By conflict resolution:", size=12, color=MUTED)
      + mono(58, 308, "   between versions 2.0 and 1.0", size=12, color=MUTED), show=[5])
a.add(a.rect(424, 118, 332, 96, C["blue"][1], C["blue"][0], rx=8, sw=1.2) + a.text(438, 140, "Maven (20-06)", size=11.5, weight="700", color=C["blue"][0])
      + a.text(438, 164, "가장 가까운 것 → money 1.0", size=11, color=TEXT) + a.text(438, 188, "직접 선언하면 그것이 이김", size=10.6, color=SUB), show=[5])
a.add(a.rect(424, 222, 332, 96, C["green"][1], C["green"][0], rx=8, sw=1.2) + a.text(438, 244, "Gradle", size=11.5, weight="700", color=C["green"][0])
      + a.text(438, 268, "가장 높은 것 → money 2.0", size=11, color=TEXT) + a.text(438, 292, "깊이·순서와 상관없이 높은 쪽이 이김", size=10.6, color=SUB), show=[5])
a.add(a.text(44, 352, "'-> 2.0' 표시 = 요청은 1.0이었지만 실제로는 2.0이 쓰임", size=11, color=TEXT, weight="700")
      + a.text(44, 376, "높은 버전이 하위 호환이라는 가정 — 대개 맞지만, 메이저 버전이 다르면 깨질 수 있어요", size=10.6, color=SUB), show=[5])
strip("같은 모듈의 버전이 부딪히면 → 가장 높은 버전 (optimistic upgrade)", [5], size=11.8)
note(["Gradle은 '새 버전은 옛 버전을 대신할 수 있다'고 가정하고 가장 높은 버전을 골라요. 순서·깊이와 무관해요.",
      "그래서 Maven에서 실행 중 NoSuchMethodError가 나던 그래프(20-06 ⓐ)가 Gradle에선 2.0으로 잘 돌아요.",
      "반대로 2.0이 1.0의 메서드를 지웠다면 lib-a 쪽이 깨져요. 어느 규칙이든 '하나만 고른다'는 사실은 같아요(20-02)."], [5], "green")

# 장면 6: 고치는 법
code_box(44, 118, 352, 150, "app/build.gradle.kts", ["implementation(libs.money) {", "    version { strictly(\"1.0\") }", "}", "// 그래프 전체에서 1.0만 허용"], [6], "purple", hl=[1])
a.add(mono(58, 254, "money:{strictly 1.0} -> 1.0 · 2.0 -> 1.0", size=10.2, color=C["green"][0], weight="700"), show=[6])
code_box(416, 118, 340, 150, "충돌을 오류로", ["configurations.all {", "  resolutionStrategy", "    .failOnVersionConflict()", "}"], [6], "red", hl=[2], hlcol="red")
a.add(mono(430, 254, "Conflict found for module", size=10, color=C["red"][0], weight="700"), show=[6])
a.add(a.text(44, 300, "그 밖에: constraints { } 로 '등장하면 이 버전 이상', platform(...)으로 BOM 가져오기(20-08)", size=10.8, color=TEXT)
      + a.text(44, 324, "버전 카탈로그(gradle/libs.versions.toml)로 버전을 한 파일에 모으고 libs.money로 참조", size=10.8, color=TEXT)
      + a.text(44, 352, "실측: strictly로 1.0 고정 · failOnVersionConflict는 :app:compileJava 실패", size=10.6, color=SUB), show=[6])
strip("버전을 정하는 건 결국 사람 — 의도를 빌드 파일에 적기", [6])
note(["strictly는 '이 버전만'이라 다른 경로의 2.0도 1.0으로 내려요. 너무 많이 쓰면 업그레이드가 막혀요.",
      "failOnVersionConflict는 모든 충돌을 오류로 만들어 사람이 정하게 해요(Maven Enforcer의 수렴 규칙과 비슷).",
      "실무에선 버전 카탈로그 + 플랫폼(BOM)으로 '정한 버전'을 한곳에 두는 게 기본이에요."], [6], "purple")

# 장면 7: 캐시
ROWS7 = [("빌드 캐시 (--build-cache)", "clean 뒤에도 :api/:core/:app compileJava FROM-CACHE", "캐시는 ~/.gradle에 — 새로 만든 폴더에서도 같은 입력이면 재사용(실측)", "green"),
         ("구성 캐시 (--configuration-cache)", "1회차 stored 3.2 s → 2회차 reused 1.9 s → 3회차 1.6 s", "빌드 스크립트 실행(구성 단계)을 건너뜀 — 이 작은 예제는 캐시 없이도 1.9~2.4 s라 차이가 작음", "blue"),
         ("데몬", "첫 실행 9~24 s → 이후 약 2 s", "JVM과 JIT·클래스 로딩을 빌드 사이에 유지", "purple")]
for k, (t, m, d, col) in enumerate(ROWS7):
    y = 118 + k * 88
    line, fill = C[col]
    a.add(a.rect(44, y, 712, 78, fill, line, rx=8, sw=1.3) + a.text(58, y + 22, t, size=12, weight="700", color=line)
          + mono(58, y + 46, m, size=10.6, weight="700") + a.text(58, y + 68, d, size=10.4, color=SUB), show=[7])
strip("UP-TO-DATE(내 폴더) · FROM-CACHE(캐시) · 구성 캐시 · 데몬", [7])
note(["요약: Gradle은 태스크 그래프를 만들고, 바뀐 것만 실행하고, 결과는 캐시에서 가져와요.",
      "implementation/api로 공개 범위를 좁히면 다시 컴파일할 범위도 좁아져요(컴파일 회피).",
      "버전 충돌은 가장 높은 것이 이기니, 의도와 다르면 strictly·제약·카탈로그로 적어 두세요."], [7], "green")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "20-07_gradle.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
