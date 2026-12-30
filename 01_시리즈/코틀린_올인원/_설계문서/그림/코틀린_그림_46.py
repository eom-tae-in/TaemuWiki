"""46 Gradle과 빌드 파트의 그림이에요. 결과는 _examples/gradle-lab을 Gradle 9.7.0, Kotlin 2.5.0으로 돌려 본 거예요."""
from kotlin_figure import Part

part = Part("46_Gradle과_빌드")

part.chain(
    "46-02_plugins-first",
    "plugins를 먼저 읽어서 이름이 생겨요",
    [("plugins { }", "먼저 실행", "main"), ("이름 만들기", "implementation", "shared"), ("나머지 컴파일", "이름을 확인", "plan"), ("설정 끝", "할 일 목록", "good")],
    note="그래서 틀린 이름은 빌드를 시작하기 전에 걸려요.",
    desc="plugins 블록을 먼저 실행해 접근자를 만들고 나머지 스크립트를 컴파일하는 순서",
    height=70,
)

part.compare(
    "46-02_typo",
    "오타를 누가 먼저 알아채나요",
    [
        ("build.gradle.kts", "good", ["컴파일러가 찾아요", "빌드 파일을 실행하기 전", "줄과 칸까지 알려 줘요"]),
        ("build.gradle (Groovy)", "now", ["실행하다가 찾아요", "그 줄에 닿았을 때", "조건문 안이면 모르고 지나가요"]),
    ],
    note="오타 하나를 양쪽에 똑같이 넣고 확인했어요.",
    desc="빌드 파일의 오타를 Kotlin DSL과 Groovy가 알아채는 시점의 비교",
)

part.pairs(
    "46-02_groovy-to-kotlin",
    "Groovy에서 온 사람은 세 가지만 바꿔요",
    [
        ("따옴표", "implementation(\"a:b:1.0\")", "큰따옴표만\n써요", "main"),
        ("괄호", "include(\"app\")", "괄호를\n적어요", "main"),
        ("넣기", "group = \"com.example\"", "=를\n적어요", "main"),
    ],
    note="Groovy에서는 작은따옴표를 쓰고 괄호와 =를 뺄 수 있어요.",
    desc="Groovy DSL을 Kotlin DSL로 옮길 때 바꾸는 따옴표, 괄호, 대입 기호",
)

part.compare(
    "46-02_register-create",
    "register는 이름만 적어 두고 기다려요",
    [
        ("tasks.register", "good", ["이름만 올려 둬요", "그 일을 시킬 때 설정해요", "안 시키면 0초"]),
        ("tasks.create", "bad", ["바로 만들어요", "안 시켜도 설정해요", "일이 많으면 느려져요"]),
    ],
    note="app:jar만 시켰더니 create 쪽의 설정 코드만 실행됐어요.",
    desc="태스크를 등록만 하는 register와 바로 만드는 create의 비교",
)

part.rows(
    "46-02_no-accessor",
    "이름이 없을 때는 글자로 불러요",
    [
        ("plugins { }로 넣은 것", "implementation(…)", "good"),
        ("파일 안에서 만든 것", "\"tool\"(…)", "now"),
        ("apply(plugin = …)", "\"implementation\"(…)", "now"),
    ],
    note="아래 둘은 스크립트를 컴파일할 때 아직 없는 이름이에요.",
    desc="타입 안전 접근자를 쓸 수 있는 경우와 문자열로 불러야 하는 경우",
    left=220,
)

part.rows(
    "46-03_four-configs",
    "누가, 언제 필요한지로 골라요",
    [
        ("implementation", "나만 써요. 대부분 이것", "good"),
        ("api", "내 공개 함수에 그 타입이 보여요", "main"),
        ("compileOnly", "컴파일할 때만 필요해요", "plan"),
        ("runtimeOnly", "실행할 때만 필요해요", "shared"),
    ],
    note="앞에 test를 붙이면 테스트에서만 써요.",
    desc="네 가지 의존성 구성과 고르는 기준",
)

part.pairs(
    "46-03_where-type-shows",
    "타입이 어디에 보이는지 찾아요",
    [
        ("인자와 결과", "nextHoliday(from: LocalDate)", "api\n밖에서도 알아야 해요", "main"),
        ("파일 안에서만", "LoggerFactory.getLogger(…)", "implementation\n나만 알면 돼요", "good"),
    ],
    note="calendar 모듈이 쓰는 라이브러리 둘이에요.",
    desc="공개 함수에 보이는 타입은 api, 안에서만 쓰는 타입은 implementation으로 고르는 예",
)

part.compare(
    "46-03_wall",
    "implementation은 벽이고 api는 창문이에요",
    [
        ("planner가 implementation", "good", ["app은 planner만 봐요", "실행할 때는 함께 있어요"]),
        ("planner가 api", "main", ["app이 calendar까지 봐요", "바뀌면 app도 영향을 받아요"]),
    ],
    note="app이 planner를, planner가 calendar를 쓰는 프로젝트예요.",
    desc="중간 모듈의 의존성 구성에 따라 바깥 모듈에 보이는 범위의 비교",
)

part.rows(
    "46-03_who-recompiles",
    "calendar를 고치면 누가 다시 컴파일될까요",
    [
        ("함수 안만 고침", "calendar만", "good"),
        ("공개 함수를 더함", "calendar, planner", "now"),
        ("더함 + api로 이음", "calendar, planner, app", "bad"),
    ],
    note="모듈이 많을수록 이 차이가 커져요.",
    desc="변경의 종류와 의존성 구성에 따라 다시 컴파일되는 모듈",
)

part.chain(
    "46-03_highest-wins",
    "버전이 다르면 높은 쪽 하나만 남아요",
    [("1.10.2", "내가 적은 것", "rest"), ("1.11.0", "다른 곳이 적은 것", "main"), ("1.11.0", "둘 다 이것을 써요", "good")],
    note="낮은 버전을 적었다고 낮은 버전을 쓰는 것이 아니에요.",
    desc="두 버전이 요청됐을 때 높은 버전 하나가 선택되는 흐름",
    height=70,
)

part.compare(
    "46-03_catalog-bom",
    "카탈로그는 이름표, BOM은 규칙이에요",
    [
        ("버전 카탈로그", "main", ["libs.versions.toml", "내가 적을 때 골라 써요", "딸려 온 것은 못 바꿔요"]),
        ("BOM (platform)", "shared", ["라이브러리 팀이 만들어요", "서로 맞는 버전 목록", "딸려 온 것에도 들어요"]),
    ],
    note="둘은 함께 써요. 카탈로그에 BOM의 버전을 적어요.",
    desc="버전 카탈로그와 BOM이 하는 일의 비교",
)

part.rows(
    "46-04_three-levels",
    "넓은 곳에 적고, 다른 것만 좁은 곳에 적어요",
    [
        ("kotlin { }", "모듈 전체. 대부분 여기", "main"),
        ("타깃 안", "jvm만, js만 (멀티플랫폼)", "shared"),
        ("태스크 하나", "테스트 컴파일만 다르게", "plan"),
    ],
    note="좁은 곳에 적은 것이 이겨요.",
    desc="컴파일러 옵션을 적는 세 단계와 우선순위",
)

part.rows(
    "46-04_three-jdks",
    "JDK 숫자가 셋이고 하는 일이 달라요",
    [
        ("Gradle을 돌리는 JDK", "빌드 도구가 도는 곳", "rest"),
        ("jvmToolchain(21)", "컴파일하고 테스트를 돌리는 JDK", "main"),
        ("jvmTarget = JVM_17", "만들어지는 .class의 버전", "good"),
    ],
    note="jvmTarget을 안 적으면 툴체인과 같아져요.",
    desc="빌드에 관여하는 세 JDK 버전의 역할",
    left=230,
)

part.chain(
    "46-04_new-api-trap",
    "숫자만 낮추면 실행할 때 터져요",
    [("Thread.ofVirtual()", "JDK 21의 메서드", "plan"), ("컴파일 통과", "jvmTarget 17", "now"), ("JVM 17에서 실행", "NoSuchMethodError", "bad")],
    note="-Xjdk-release=17을 더하면 가운데에서 막혀요.",
    desc="jvmTarget만 낮추면 새 JDK의 메서드가 컴파일을 통과하고 옛 JVM에서 실패하는 과정",
    height=70,
)

part.compare(
    "46-04_source-sets",
    "test는 main의 속까지 볼 수 있어요",
    [
        ("main", "main", ["src/main/kotlin", "배포되는 코드", "test를 몰라요"]),
        ("test", "shared", ["src/test/kotlin", "배포되지 않아요", "main의 internal도 봐요"]),
    ],
    note="컴파일도 따로, 라이브러리도 따로예요.",
    desc="main과 test 소스셋의 위치와 보이는 범위",
)

part.chain(
    "46-04_what-it-adds",
    "플러그인 한 줄이 세 가지를 더해요",
    [("kotlin(\"jvm\")", "한 줄", "main"), ("태스크", "compileKotlin", "shared"), ("설정 블록", "kotlin { }", "plan"), ("표준 라이브러리", "kotlin-stdlib", "good")],
    note="소스 폴더 src/main/kotlin도 이때 정해져요.",
    desc="코틀린 JVM 플러그인을 적용하면 생기는 태스크, 설정 블록, 표준 라이브러리",
    height=70,
)

part.chain(
    "46-01_three-phases",
    "목록을 다 만든 다음에 일을 시작해요",
    [("초기화", "모듈이 몇 개지?", "main"), ("구성", "할 일을 이어요", "plan"), ("실행", "필요한 것만 해요", "good")],
    labels=["모듈 목록", "태스크 그래프"],
    note="빌드 파일에 적은 코드는 거의 다 구성에서 움직여요.",
    desc="Gradle 명령 하나가 초기화, 구성, 실행을 차례로 지나는 흐름",
    height=70,
)

part.rows(
    "46-01_three-words",
    "낱말 셋이면 빌드 파일을 읽어요",
    [
        ("프로젝트", "모듈 하나. 빌드 파일도 하나", "main"),
        ("태스크", "할 일 하나. compileKotlin, test", "good"),
        ("플러그인", "태스크를 한꺼번에 넣어 주는 꾸러미", "plan"),
    ],
    note="적은 적 없는 test가 있는 까닭은 플러그인이 넣어서예요.",
    desc="Gradle의 프로젝트, 태스크, 플러그인이 하는 일",
)

part.timeline(
    "46-01_order",
    "두 모듈의 구성이 다 끝나야 첫 실행이 시작돼요",
    [
        ("settings", [(0, 1, "초기화", "main")]),
        ("app", [(1, 2, "읽기", "plan"), (3, 4, "준비", "plan"), (6, 7, "컴파일", "good"), (7, 8, "묶기", "good")]),
        ("calendar", [(2, 3, "읽기", "plan"), (4, 5, "준비", "plan"), (5, 6, "컴파일", "good")]),
    ],
    end=8,
    note="보라가 구성, 초록이 실행이에요. 숫자는 찍힌 차례예요.",
    desc="settings, app, calendar의 코드가 초기화, 구성, 실행 차례로 찍힌 순서",
    unit="",
    step=1,
)

part.compare(
    "46-01_two-places",
    "같은 태스크 안에서도 움직이는 때가 달라요",
    [
        ("블록 바로 아래", "plan", ["구성 단계에서 움직여요", "입력과 출력을 적는 곳", "안 시켜도 열릴 수 있어요"]),
        ("doLast { } 안", "good", ["실행 단계에서 움직여요", "진짜 일을 적는 곳", "시켰을 때만 해요"]),
    ],
    note="파일을 지우고 쓰는 코드는 오른쪽에 적어요.",
    desc="태스크 블록 바로 아래의 코드와 doLast 안의 코드가 실행되는 단계의 비교",
)

part.rows(
    "46-01_wipe",
    "목록만 물었는데 폴더가 사라졌어요",
    [
        ("gradlew help", "블록을 열지 않아서 폴더가 남아요", "good"),
        ("gradlew :app:pack", "wipe의 블록은 열지 않아서 폴더가 남아요", "good"),
        ("gradlew tasks", "설명을 읽으려고 블록을 열어요. 폴더가 지워져요", "bad"),
    ],
    note="지우는 코드를 doLast 밖에 적은 태스크로 확인했어요.",
    desc="구성 단계에 파일을 지우는 코드를 적었을 때 명령별 결과",
    left=200,
)

part.chain(
    "46-01_graph",
    "app의 묶기는 달력의 컴파일부터 시작해요",
    [(":calendar:compile", "먼저 끝나야 해요", "main"), (":app:compile", "그다음", "main"), (":app:pack", "시킨 태스크", "good")],
    note=":app:report는 아무와도 이어지지 않아 실행되지 않아요.",
    desc="calendar의 compile, app의 compile, app의 pack 차례로 이어진 태스크 그래프",
    height=70,
)

part.branch(
    "46-01_where-to-write",
    "이 코드는 어디에 적을까요?",
    "무엇을 하는 코드인가요?",
    [
        ("모듈을 더해요", "settings.gradle.kts", "초기화에서 읽어요", "main"),
        ("값과 관계를 정해요", "태스크 블록 바로 아래", "구성에서 읽어요", "plan"),
        ("파일을 만들고 지워요", "doLast { } 안", "실행에서 움직여요", "good"),
    ],
    note="빌드 파일의 맨 바깥에는 plugins와 dependencies 같은 설정만 둬요.",
    desc="하려는 일에 따라 코드를 적을 자리를 고르는 그림",
)

part.compare(
    "46-05_before-after",
    "되풀이하던 설정에 이름을 붙였어요",
    [
        ("옮기기 전: 모듈마다", "bad", ["JDK 21을 셋 다 적어요", "테스트 도구도 셋 다 적어요", "하나만 빠뜨려도 달라져요"]),
        ("옮긴 뒤: 한 줄", "good", ["id(\"lab.kotlin-library\")", "설정은 build-logic 한 곳에", "모듈에는 의존성만 남아요"]),
    ],
    note="calendar의 빌드 파일이 빈 줄을 빼고 21줄에서 5줄로 줄었어요.",
    desc="같은 설정을 모듈마다 적을 때와 컨벤션 플러그인으로 옮겼을 때의 비교",
)

part.chain(
    "46-05_file-is-plugin",
    "파일 이름이 그대로 플러그인 이름이에요",
    [("스크립트 파일", "base.gradle.kts", "plan"), ("kotlin-dsl", "플러그인으로 만들어요", "shared"), ("모듈의 빌드 파일", "id(\"base\")", "good")],
    note="확장자 .gradle.kts만 떼면 돼요. 예제의 진짜 이름은 lab.kotlin-base예요.",
    desc="build-logic의 스크립트 파일이 플러그인이 되어 모듈에서 쓰이는 흐름",
    height=70,
)

part.rows(
    "46-05_layers",
    "공통 설정을 바탕에 깔고 하나씩 얹어요",
    [
        ("kotlin-base", "JDK 21, 테스트 도구. 셋 다 써요", "shared"),
        ("kotlin-library", "+ explicitApi, 경고를 오류로", "main"),
        ("app의 빌드 파일", "base + application 플러그인", "good"),
    ],
    note="한 모듈만 쓰는 설정은 플러그인으로 올리지 않아요.",
    desc="기본 컨벤션 플러그인 위에 라이브러리용과 앱용 설정을 얹은 구조",
)

part.compare(
    "46-05_cycle",
    "서로 기대면 빌드가 시작되지 않아요",
    [
        ("calendar ⇄ planner", "bad", ["둘 다 상대가 먼저예요", "Circular dependency", "컴파일을 시작도 못 해요"]),
        ("둘 다 → 새 모듈", "good", ["함께 쓰는 것만 옮겨요", "화살표가 한쪽으로 흘러요", "바뀔 일이 적은 것을 아래에"]),
    ],
    note="왼쪽은 의존성 한 줄을 거꾸로 더해 확인했어요.",
    desc="두 모듈이 서로 의존할 때의 오류와 공통 모듈로 푸는 방법",
)

part.branch(
    "46-05_split",
    "모듈로 나눌까요, 패키지로 나눌까요?",
    "왜 나누려고 하나요?",
    [
        ("그냥 정리하려고", "패키지", "폴더만 나눠도 충분해요", "good"),
        ("안을 감추려고", "모듈", "internal이 경계가 돼요", "main"),
        ("따로 쓰거나 배포", "모듈", "필요한 것만 가져가요", "main"),
        ("다시 컴파일을 줄이려고", "모듈", "안 바뀐 쪽을 건너뛰어요", "main"),
    ],
    note="모듈이 늘면 빌드 파일과 구성 시간도 늘어요.",
    desc="나누려는 까닭에 따라 패키지와 모듈을 고르는 그림",
)

part.rows(
    "46-05_three-homes",
    "공통 설정을 둘 수 있는 곳은 셋이에요",
    [
        ("build-logic", "따로 된 빌드. 공식 권장", "good"),
        ("buildSrc", "정해진 폴더 이름. 시험해 볼 때", "now"),
        ("subprojects { }", "다른 모듈에 몰래 끼워 넣어요", "bad"),
    ],
    note="맨 아래는 모듈의 빌드 파일만 봐서는 설정을 알 수 없어요.",
    desc="컨벤션 설정을 두는 세 위치의 비교",
    left=190,
)

part.rows(
    "46-05_edit-cost",
    "공통 설정을 고치면 모두 다시 컴파일돼요",
    [
        ("아무것도 안 고침", "태스크 13개가 그대로예요", "good"),
        ("library에 주석 한 줄", "세 모듈 다 다시 컴파일해요", "bad"),
        ("library에 옵션 하나", "세 모듈 다 다시 컴파일해요", "bad"),
    ],
    note="app은 library를 쓰지 않는데도 다시 컴파일됐어요.",
    desc="컨벤션 플러그인을 고친 뒤 다시 컴파일되는 모듈의 범위",
    left=200,
)

part.rows(
    "46-06_four-skips",
    "빠른 빌드는 네 가지를 건너뛰어요",
    [
        ("데몬", "Gradle을 켜는 시간", "main"),
        ("구성 캐시", "빌드 파일을 읽는 시간", "plan"),
        ("UP-TO-DATE", "안 바뀐 태스크", "good"),
        ("빌드 캐시", "예전에 해 본 태스크", "shared"),
    ],
    note="위에서부터 빌드가 지나가는 차례예요.",
    desc="데몬, 구성 캐시, 최신 확인, 빌드 캐시가 각각 건너뛰는 것",
)

part.compare(
    "46-06_clean",
    "clean 뒤에 무엇이 남아 있나요",
    [
        ("UP-TO-DATE", "now", ["build 폴더를 봐요", "clean하면 사라져요", "이 폴더에서만 통해요"]),
        ("빌드 캐시", "good", ["따로 둔 보관함을 봐요", "clean해도 남아요", "브랜치를 오가도 꺼내 써요"]),
    ],
    note="clean한 뒤 :app:jar를 다시 시켜 셋 다 FROM-CACHE를 봤어요.",
    desc="최신 확인과 빌드 캐시가 보는 곳의 차이",
)

part.rows(
    "46-06_config-cache-key",
    "무엇이 바뀌면 빌드 파일을 다시 읽을까요",
    [
        ("소스 파일을 고침", "저장한 것을 다시 써요", "good"),
        ("빌드 파일을 고침", "처음부터 다시 읽어요", "bad"),
        ("환경 변수가 바뀜", "읽어 간 값이라면 다시 읽어요", "bad"),
    ],
    note="다시 읽은 까닭은 출력의 첫 줄에 적혀요.",
    desc="구성 캐시를 다시 쓰는 경우와 버리는 경우",
    left=200,
)

part.compare(
    "46-06_measured",
    "모듈이 많을수록 차이가 커요",
    [
        ("구성 캐시", "main", ["끄면 3.2~3.4초", "켜면 1.2초", "할 일이 없을 때 잰 시간"]),
        ("모듈 병렬 실행", "plan", ["끄면 22초", "켜면 13~18초", "여섯 모듈을 새로 컴파일"]),
    ],
    note="이 시리즈의 예제 빌드를 애플 M1에서 쟀어요. 숫자는 컴퓨터마다 달라요.",
    desc="예제 빌드에서 구성 캐시와 병렬 실행을 켜고 끈 시간",
)

part.branch(
    "46-06_slow-build",
    "빌드가 느려요. 어디부터 볼까요?",
    "마지막 화면에서 무엇이 보이나요?",
    [
        ("할 일이 없어도 느림", "구성 캐시", "읽는 시간이 문제예요", "main"),
        ("하나 고쳤는데 여럿 컴파일", "모듈과 ABI", "경계가 문제예요", "plan"),
        ("한 모듈의 컴파일만 김", "코틀린 빌드 리포트", "안쪽 단계를 봐요", "shared"),
        ("데몬이 자꾸 새로 뜸", "org.gradle.jvmargs", "메모리가 모자라요", "bad"),
    ],
    note="캐시부터 늘리기 전에 어디가 느린지 먼저 봐요.",
    desc="느린 빌드의 증상에 따라 먼저 볼 곳을 고르는 그림",
)

part.branch(
    "46-07_choose",
    "어떤 빌드 도구를 쓸까요?",
    "지금 상황은 어떤가요?",
    [
        ("새 프로젝트, KMP", "Gradle", "코틀린의 기본 선택", "good"),
        ("이미 Maven을 쓰는 서버", "Maven", "안정. 확장 한 줄이면 돼요", "main"),
        ("작은 JVM 앱으로 실험", "Kotlin Toolchain", "알파. 아직 바뀌어요", "now"),
        ("파일 하나만 돌려 봐요", "kotlinc", "빌드 도구가 필요 없어요", "shared"),
    ],
    note="Build Tools API는 빌드 도구를 만드는 사람이 써요.",
    desc="상황에 따라 Gradle, Maven, Kotlin Toolchain, kotlinc를 고르는 그림",
)

part.rows(
    "46-07_extensions",
    "extensions 한 줄이 네 가지를 해 줘요",
    [
        ("소스 폴더", "코틀린 소스가 있는 폴더를 찾아 넣어요", "good"),
        ("표준 라이브러리", "의존성에 없으면 더해요", "good"),
        ("JVM 버전", "자바에 적은 21을 그대로 따라가요", "good"),
        ("컴파일 순서", "코틀린을 자바보다 먼저 컴파일해요", "good"),
    ],
    note="빼고 돌리면 자바가 코틀린 클래스를 못 찾아 멈춰요.",
    desc="Maven 플러그인의 extensions 설정이 자동으로 해 주는 네 가지",
    left=170,
)

part.rows(
    "46-07_toolchain",
    "Kotlin Toolchain은 고를 것을 줄였어요",
    [
        ("product", "무엇을 만드는지 한 줄로 골라요", "main"),
        ("dependencies", "쓸 라이브러리의 목록이에요", "main"),
        ("settings", "컴파일러와 JDK의 값을 정해요", "main"),
        ("태스크", "여기에 적지 않아요. 정해진 명령을 써요", "rest"),
    ],
    note="0.15.0의 공식 문서로 확인했어요. 알파라 바뀔 수 있어요.",
    desc="Kotlin Toolchain의 module.yaml에 적는 세 칸과 적지 않는 태스크",
    left=170,
)

part.compare(
    "46-07_script-vs-data",
    "빌드 파일이 코드인가요, 자료인가요",
    [
        ("build.gradle.kts", "main", ["실행하는 코드예요", "무엇이든 할 수 있어요", "읽으려면 실행해야 해요"]),
        ("pom.xml, module.yaml", "plan", ["적어 둔 자료예요", "정해진 칸만 채워요", "도구가 그대로 읽어요"]),
    ],
    note="새 기능이 필요할 때 왼쪽은 직접 짜고, 오른쪽은 플러그인을 찾아요.",
    desc="코드로 쓰는 빌드 파일과 선언형 빌드 파일의 차이",
)

part.chain(
    "46-07_build-tools-api",
    "빌드 도구와 컴파일러 사이에 문을 하나 뒀어요",
    [("빌드 도구", "Gradle, Maven…", "main"), ("Build Tools API", "정해진 문", "shared"), ("코틀린 컴파일러", "버전을 고를 수 있어요", "plan")],
    note="KGP 2.5.0으로 컴파일러 2.4.21을 불러 확인했어요.",
    desc="빌드 도구가 Build Tools API를 거쳐 코틀린 컴파일러를 부르는 구조",
    height=70,
)

part.rows(
    "46-08_four-locks",
    "네 군데를 고정하면 결과가 같아져요",
    [
        ("Gradle", "Wrapper의 버전과 체크섬", "main"),
        ("JDK", "jvmToolchain(21)", "plan"),
        ("의존성", "버전 잠금과 파일 검증", "shared"),
        ("결과물", "시각을 넣지 않은 jar", "good"),
    ],
    note="하나라도 풀려 있으면 어제와 오늘의 결과가 달라질 수 있어요.",
    desc="재현 가능한 빌드를 위해 고정하는 네 가지",
)

part.compare(
    "46-08_lock-vs-verify",
    "잠금은 번호를, 검증은 내용을 봐요",
    [
        ("gradle.lockfile", "plan", ["몇 번 버전인가요", "2.0.+가 움직이지 않아요", "버전이 다르면 멈춰요"]),
        ("verification-metadata", "good", ["그 파일이 맞나요", "바꿔치기를 알아채요", "내용이 다르면 멈춰요"]),
    ],
    note="둘은 막는 것이 달라서 함께 써요.",
    desc="의존성 잠금과 의존성 검증이 확인하는 것의 비교",
)

part.timeline(
    "46-08_moving-version",
    "2.0.+는 새 버전이 나온 날 조용히 바뀌어요",
    [
        ("잠그지 않음", [(4, 22, "2.0.19", "now"), (22, 30, "2.0.20", "bad")]),
        ("잠금", [(4, 30, "2.0.19 그대로", "good")]),
    ],
    end=30,
    note="숫자는 2026년 9월의 날짜예요. slf4j 2.0.20이 22일에 나왔어요.",
    desc="동적 버전을 잠갔을 때와 잠그지 않았을 때 새 버전이 나온 뒤의 차이",
    unit="일",
    step=10,
)

part.rows(
    "46-08_same-jar",
    "두 폴더에서 만든 jar가 바이트 하나까지 같아요",
    [
        ("폴더 두 곳에서 따로", "기본 설정 그대로면 체크섬이 같아요", "good"),
        ("몇 초 뒤에 다시", "파일의 시각을 남기게 하면 체크섬이 달라져요", "bad"),
    ],
    note="Gradle 9는 jar 안의 시각을 1980년 2월 1일로 적어요.",
    desc="기본 설정과 파일 시각 보존 설정에서 jar의 체크섬 비교",
    left=200,
)

part.chain(
    "46-08_wrapper-twice",
    "버전만 올리면 래퍼 자신은 옛것이에요",
    [("wrapper 한 번", "properties만 새것", "now"), ("wrapper 두 번", "jar와 스크립트도 새것", "good"), ("커밋", "네 파일을 함께", "main")],
    note="이 시리즈의 예제도 9.7.0을 쓰면서 jar는 8.14의 것이었어요.",
    desc="wrapper 태스크를 한 번 실행했을 때와 두 번 실행했을 때 바뀌는 파일",
    height=70,
)

part.rows(
    "46-99_map",
    "빌드 파일은 다섯 가지를 물으며 읽어요",
    [
        ("plugins", "무엇을 채워 주나요?", "plan"),
        ("dependencies", "누구에게까지 보이나요?", "main"),
        ("tasks", "언제 움직이나요?", "good"),
        ("gradle.properties", "무엇을 건너뛰나요?", "shared"),
        ("버전 숫자", "내일도 같은가요?", "now"),
    ],
    note="답을 모르겠는 줄이 있으면 그 노트로 돌아가요.",
    desc="빌드 파일의 다섯 부분을 읽을 때 물어볼 것",
    left=190,
)

part.rows(
    "46-99_four-runs",
    "고친 곳에 따라 컴파일하는 모듈이 달라요",
    [
        ("그대로", "컴파일하지 않고 실행만 해요", "good"),
        ("함수 본문", "calendar만 컴파일해요", "good"),
        ("새 공개 함수", "calendar와 planner를 컴파일해요", "now"),
        ("clean", "셋 다 캐시에서 꺼내요", "main"),
    ],
    note="네 번 다 구성 캐시를 다시 써서 빌드 파일은 읽지 않았어요.",
    desc="calendar를 고친 정도에 따라 다시 컴파일되는 모듈",
    left=170,
)
