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
