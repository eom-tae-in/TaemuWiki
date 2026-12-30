"""40 Kotlin/JVM과 자바 상호운용 파트의 그림이에요. 결과는 _examples/java-interop의 테스트가, 바이트코드는 platform-jvm의 스냅숏이 근거예요."""
from kotlin_figure import Part

part = Part("40_Kotlin_JVM과_자바_상호운용")

part.chain(
    "40-01_four-jobs",
    "JVM은 읽고, 통역하고, 자주 쓰면 번역해요",
    [(".class", "바이트코드", "rest"), ("읽기", "처음 쓸 때", "main"), ("통역", "한 줄씩 실행", "shared"), ("번역(JIT)", "자주 쓰는 것만", "good")],
    note="그래서 켠 직후에는 느리고, 쓸수록 빨라져요.",
    desc="클래스 파일을 처음 쓸 때 읽고 인터프리터로 실행하다가 자주 쓰는 것만 JIT로 번역하는 흐름",
    height=70,
)

part.rows(
    "40-01_warm-up",
    "같은 함수가 쓸수록 빨라져요",
    [
        ("처음 10번", "한 번에 약 6,900ns", "rest"),
        ("2만 번 쓴 뒤", "한 번에 약 620ns", "good"),
        ("번역을 끄면", "2만 번 뒤에도 약 7,000ns", "bad"),
    ],
    note="1부터 1,000까지 끝자리를 더하는 함수예요. Apple M1, JDK 21.",
    desc="JIT 컴파일 전과 후, JIT를 껐을 때 같은 함수가 걸린 시간의 비교",
)

part.compare(
    "40-01_stack-heap",
    "부르는 순서는 스택에, 객체는 힙에 있어요",
    [
        ("스택 (스레드마다)", "main", ["pay: cart를 가리킴", "checkout: cart를 가리킴", "함수가 끝나면 사라져요"]),
        ("힙 (다 함께)", "shared", ["Cart(owner = 하늘)", "가리키는 곳이 없어지면", "GC가 치워요"]),
    ],
    note="너무 깊이 부르면 스택이, 너무 많이 만들면 힙이 넘쳐요.",
    desc="호출 프레임이 쌓이는 스레드별 스택과 객체가 놓이는 공유 힙의 비교",
)

part.rows(
    "40-02_five-groups",
    "명령어는 다섯 무리만 알면 읽혀요",
    [
        ("꺼내고 넣기", "iload, istore", "main"),
        ("놓기", "iconst_0, ldc", "shared"),
        ("부르기", "invokestatic, invokevirtual", "plan"),
        ("건너뛰기", "ifnull, goto", "now"),
        ("돌려주기", "ireturn, areturn", "good"),
    ],
    note="앞 글자가 종류예요. i는 Int, a는 객체예요.",
    desc="바이트코드 명령어를 꺼내고 넣기, 놓기, 부르기, 건너뛰기, 돌려주기로 나눈 표",
)

part.rows(
    "40-02_stack-steps",
    "sum += number를 접시 쌓듯 계산해요",
    [
        ("iload_1", "[sum]", "main"),
        ("iload_2", "[sum, number]", "main"),
        ("iadd", "[sum + number]", "shared"),
        ("istore_1", "[ ]  결과는 sum 칸으로", "good"),
    ],
    note="대괄호가 접시 더미예요. 오른쪽이 맨 위예요.",
    desc="더하기 한 줄이 네 명령어로 스택을 쓰는 순서",
)

part.rows(
    "40-03_where-it-goes",
    "JVM에 없는 것은 있는 것으로 바꿔요",
    [
        ("최상위 함수", "파일이름Kt의 static 메서드", "main"),
        ("프로퍼티", "private 필드와 get/set 메서드", "main"),
        ("확장 함수", "대상을 첫 인자로 받아요", "shared"),
        ("object", "INSTANCE 필드에 하나", "shared"),
        ("기본 인자", "빈 곳을 채우는 …$default 메서드", "plan"),
        ("suspend", "Continuation 인자를 더해요", "plan"),
    ],
    note="이름에 $가 있으면 컴파일러가 만든 거예요.",
    desc="코틀린 구성 요소가 JVM의 클래스, 필드, 메서드로 바뀌는 대응",
)

part.compare(
    "40-03_int-two-ways",
    "Int는 물음표 하나로 상자에 담겨요",
    [
        ("Int", "good", ["JVM의 int", "값이 그대로 있어요", "null을 담을 수 없어요"]),
        ("Int?, List<Int>의 원소", "shared", ["JVM의 Integer", "객체에 담아요", "null을 담을 수 있어요"]),
    ],
    note="평소에는 신경 쓰지 않아도 돼요. 수백만 개를 다룰 때만 봐요.",
    desc="널이 될 수 없는 Int와 널이 될 수 있는 Int의 JVM 표현 비교",
)

part.pairs(
    "40-04_java-through-kotlin",
    "자바 메서드가 코틀린답게 보여요",
    [
        ("이름 바꾸기", 'member.name = "하늘"', "setName\n부르기", "good"),
        ("상태 보기", "member.isActive", "isActive()\n부르기", "good"),
        ("람다 넘기기", "shelf.onAdded { seen += it }", "AddedListener\n객체가 돼요", "good"),
        ("n번째 꺼내기", "shelf[0]", "get(0)\n부르기", "good"),
    ],
    note="자바 쪽 코드는 하나도 고치지 않았어요.",
    desc="코틀린에서 자바의 게터, 세터, 인터페이스, get을 부르는 네 가지 모양",
)

part.rows(
    "40-04_null-three",
    "자바의 표시가 코틀린의 물음표가 돼요",
    [
        ("표시 없음", "String!   모름. 막지도 돕지도 않아요", "bad"),
        ("@Nullable", "String?   확인해야 써요", "good"),
        ("@NonNull", "String   그냥 써요", "good"),
        ("@NullMarked", "표시가 없으면 다 String으로 봐요", "main"),
    ],
    note="JSpecify 표시를 어기면 2.1.0부터 컴파일 오류예요.",
    desc="자바의 널 표시에 따라 코틀린에서 보이는 타입",
)

part.compare(
    "40-04_window",
    "읽기 전용 List는 창문이에요",
    [
        ("shelf.titles", "bad", ["자바의 목록을 그대로 봐요", "자바가 바꾸면 같이 바뀌어요"]),
        ("shelf.titles.toList()", "good", ["그 순간을 베껴요", "나중에 바뀌지 않아요"]),
    ],
    note="오래 들고 있거나 다른 스레드에 줄 때는 베껴요.",
    desc="자바 목록을 그대로 보는 것과 toList로 베끼는 것의 비교",
)

part.pairs(
    "40-05_before-after",
    "어노테이션 몇 개로 자바 쪽이 편해져요",
    [
        ("TitlesKt 그대로", "shortTitle(book.getTitle(), 5, \"…\")", "인자를\n다 적어요", "bad"),
        ("이름과 기본값", "BookTitles.shorten(book.getTitle())", "필요한\n것만", "good"),
        ("companion", 'Book.Companion.plain("코틀린 이야기")', "Companion을\n거쳐요", "bad"),
        ("@JvmStatic", 'Book.of("코틀린 이야기")', "자바의\nstatic처럼", "good"),
    ],
    note="코틀린에서 부르는 모양은 그대로예요.",
    desc="어노테이션을 붙이기 전과 뒤에 자바에서 코틀린을 부르는 코드 비교",
)

part.rows(
    "40-05_annotations",
    "불편한 것마다 하나씩 있어요",
    [
        ("@file:JvmName", "클래스 이름에서 Kt를 없애요", "main"),
        ("@JvmOverloads", "기본값 있는 인자를 빼게 해요", "main"),
        ("@JvmStatic", "Companion 없이 불러요", "shared"),
        ("@JvmField", "get 없이 필드로 읽게 해요", "shared"),
        ("@Throws", "자바에서 catch할 수 있게 해요", "plan"),
    ],
    note="자바가 부르는 코드에만 붙여요. 코틀린끼리는 필요 없어요.",
    desc="자바에서 부르기 편하게 만드는 다섯 어노테이션과 하는 일",
    left=180,
)

part.chain(
    "40-06_order",
    "가장자리부터 옮기면 매일 배포할 수 있어요",
    [("1. 테스트", "지금 동작을 적기", "main"), ("2. 새 파일", "새로 쓰는 것만", "shared"), ("3. 가장자리", "기대는 곳 적은 것", "shared"), ("4. 가운데", "모두가 쓰는 것", "good")],
    note="자바와 코틀린은 같은 폴더에서 서로를 불러요. 멈춰도 되는 길이에요.",
    desc="테스트, 새 파일, 가장자리, 가운데 순서로 자바를 코틀린으로 옮기는 흐름",
    height=70,
)

part.chain(
    "40-06_mixed-build",
    "코틀린이 먼저, 자바가 다음에 컴파일돼요",
    [("compileKotlin", "자바 소스를 읽어요", "shared"), ("코틀린 .class", "결과물", "rest"), ("compileJava", "그것을 읽어요", "main")],
    note="그래서 서로 부를 수 있어요. 자바 쪽 도구가 만든 코드는 이때 아직 없어요.",
    desc="코틀린 컴파일러가 자바 소스를 읽고 먼저 컴파일한 뒤 자바 컴파일러가 그 결과를 읽는 순서",
    height=70,
)

part.compare(
    "40-06_literal-or-kotlin",
    "옮기기와 다듬기는 다른 날에 해요",
    [
        ("한 줄씩 옮긴 것", "rest", ["var와 for가 그대로", "자바와 나란히 견줄 수 있어요", "먼저 커밋해요"]),
        ("다듬은 것", "good", ["sumOf, firstOrNull", "뜻이 바로 보여요", "테스트가 지켜 줘요"]),
    ],
    note="둘을 섞으면 무엇이 결과를 바꿨는지 찾기 어려워요.",
    desc="자바를 그대로 옮긴 코드와 코틀린답게 다듬은 코드를 나눠 커밋하는 비교",
)

part.compare(
    "40-02_frame",
    "함수 하나에 칸과 접시 더미가 하나씩 있어요",
    [
        ("지역 변수 칸", "main", ["0번: limit", "1번: sum", "2번: number"]),
        ("피연산자 스택", "shared", ["계산할 값을 잠깐 쌓아요", "맨 위의 것부터 써요", "계산이 끝나면 비어요"]),
    ],
    note="iload_1은 1번 칸에서 더미로, istore_1은 더미에서 1번 칸으로 옮겨요.",
    desc="지역 변수 칸과 피연산자 스택이 한 프레임 안에 있는 모습",
)

part.compare(
    "40-03_file-to-class",
    "파일이 클래스가 되고 줄마다 자리가 생겨요",
    [
        ("Shapes.kt에 적은 것", "main", ["const val LIMIT", "var visits", "fun String.shout()"]),
        ("ShapesKt에 남은 것", "shared", ["필드 LIMIT", "필드 visits와 메서드 둘", "메서드 shout(String)"]),
    ],
    note="클래스를 적지 않았는데 클래스가 하나 생겼어요.",
    desc="최상위 선언 세 줄이 ShapesKt 클래스의 필드와 메서드가 되는 비교",
)

part.chain(
    "40-03_default-mask",
    "뺀 인자는 표시를 보고 채워요",
    [("countOr(null)", "내가 적은 것", "main"), ("countOr$default", "2 = 두 번째를 뺐음", "plan"), ("countOr(null, 0)", "0을 채워 불러요", "good")],
    note="기본값은 부르는 쪽이 아니라 $default 안에 있어요.",
    desc="기본 인자를 뺀 호출이 표시를 받은 도우미 메서드를 거쳐 원래 함수로 가는 흐름",
    height=70,
)

part.pairs(
    "40-04_where-it-stops",
    "타입을 적은 만큼 빨리 알아차려요",
    [
        ("적지 않음", "val nickname = …", "쓰는 줄에서\n멈춰요", "bad"),
        ("String", "val nickname: String = …", "받는 줄에서\n멈춰요", "now"),
        ("String?", "val nickname: String? = …", "확인하고\n써요", "good"),
    ],
    note="별명이 없는 회원의 findNickname()을 받은 결과예요.",
    desc="플랫폼 타입을 받는 세 가지 방법과 null일 때 멈추는 자리",
)

part.rows(
    "40-05_members",
    "프로퍼티는 메서드로 보여요",
    [
        ("val title", "book.getTitle()", "main"),
        ("var stock", "getStock(), setStock(3)", "main"),
        ("fun plain", "Book.Companion.plain(…)", "bad"),
        ("@JvmStatic of", "Book.of(…)", "good"),
        ("@JvmField EMPTY", "Book.EMPTY", "good"),
    ],
    note="아래 둘은 어노테이션의 몫이에요.",
    desc="Book의 멤버가 자바에서 보이는 이름",
)

part.compare(
    "40-05_throws",
    "@Throws가 있어야 자바가 잡을 수 있어요",
    [
        ("loadQuietly", "bad", ["throws가 안 보여요", "catch (IOException …)를", "자바가 컴파일하지 않아요"]),
        ("@Throws load", "good", ["throws IOException", "자바가 잡을 수 있어요", "안 잡으면 알려 줘요"]),
    ],
    note="던지는 예외는 둘 다 같아요. 자바에 보이는 것만 달라요.",
    desc="@Throws가 없는 함수와 있는 함수를 자바에서 부를 때의 차이",
)

part.rows(
    "40-06_look-for",
    "변환기의 결과에서 네 가지를 봐요",
    [
        ("!!", "정말 null일 수 있나?", "bad"),
        ("var", "안 바뀌면 val로", "now"),
        ("companion 함수", "최상위 함수로 옮길 수 있나?", "main"),
        ("값만 담는 클래스", "data class로", "good"),
    ],
    note="변환기는 문법을 옮길 뿐 뜻은 몰라요.",
    desc="자바 코틀린 변환기의 결과에서 사람이 확인할 네 가지",
)

part.rows(
    "40-03_screen",
    "클래스 안의 문법도 필드와 메서드가 돼요",
    [
        ("lateinit title", "public 필드. 게터가 비었는지 확인해요", "main"),
        ("width by lazy", "필드 width$delegate에 물어봐요", "shared"),
        ("internal refresh", "public. 이름 뒤에 모듈 이름이 붙어요", "plan"),
    ],
    note="internal은 막는 것이 아니라 말리는 거예요.",
    desc="lateinit, by lazy, internal이 JVM에서 남긴 필드와 메서드",
)

part.compare(
    "40-05_value-class",
    "value class는 자바에서 알맹이만 보여요",
    [
        ("shelfOf(isbn: Isbn)", "bad", ["JVM 이름 shelfOf-g6Vrrpc", "자바 이름에 -를 못 써요", "부를 길이 없어요"]),
        ("@JvmName을 붙인 것", "good", ["JVM 이름 shelfOfIsbn", "String을 받아요", "그냥 불러요"]),
    ],
    note="Isbn이라는 구별은 자바 쪽에서 사라져요.",
    desc="value class를 받는 함수가 자바에서 보이는 이름의 비교",
)
