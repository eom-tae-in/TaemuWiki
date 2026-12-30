from kotlin_figure import Part

part = Part("22_어노테이션·리플렉션·메타프로그래밍")

part.chain(
    "22-01_sticker",
    "붙이기만 해서는 아무 일도 없어요",
    [
        ("붙이기", "@MaxLength(8)", "main"),
        ("함께 저장", "클래스 파일", "rest"),
        ("누군가 읽기", "컴파일러나 도구", "good"),
    ],
    note="일은 스티커가 아니라 스티커를 읽는 쪽이 해요.",
    desc="어노테이션을 붙이고 저장한 뒤 다른 코드가 읽어야 효과가 생기는 순서",
)

part.pairs(
    "22-01_places",
    "val 하나에 붙일 자리가 넷이에요",
    [
        ("기본", "@Plain val first: Int", "param, property", "main"),
        ("property에 못 붙임", "@ForJava val second: Int", "param, field", "shared"),
        ("자리를 지정", "@get:Plain val third: Int", "get", "plan"),
        ("모두", "@all:Plain val fourth: Int", "네 곳 모두", "good"),
    ],
    note="자바 도구가 읽는다면 그 도구가 보는 자리를 확인해요.",
    desc="생성자의 val에 어노테이션을 붙이는 네 가지 방법과 실제로 붙는 자리",
)

part.rows(
    "22-01_retention",
    "스티커를 어디까지 남길까요",
    [
        ("SOURCE", "컴파일하면 떼어요", "rest"),
        ("BINARY", "파일에는 남고 리플렉션은 못 봐요", "shared"),
        ("RUNTIME (기본)", "실행 중에도 읽을 수 있어요", "good"),
    ],
    note="자바의 기본은 CLASS라서, 옮길 때 달라지는 점이에요.",
    desc="어노테이션 보존 정책 세 가지와 각각 읽을 수 있는 때",
)

part.rows(
    "22-02_readers",
    "표준 어노테이션은 읽는 쪽이 정해져 있어요",
    [
        ("@Deprecated, @Suppress", "컴파일러와 IDE", "main"),
        ("@OptIn, @RequiresOptIn", "컴파일러", "main"),
        ("@Jvm…, @Throws", "바이트코드를 만드는 쪽", "plan"),
        ("@Target, @Retention", "어노테이션을 다루는 컴파일러", "rest"),
    ],
    note="누가 읽는지 알면 무슨 일이 생길지 짐작할 수 있어요.",
    desc="자주 쓰는 표준 어노테이션과 그것을 읽는 도구",
    left=220,
)

part.chain(
    "22-02_goodbye",
    "함수 하나를 떠나보내는 순서",
    [
        ("WARNING", "경고만 나요", "shared"),
        ("ERROR", "새로 못 써요", "plan"),
        ("HIDDEN", "코드에서 안 보여요", "rest"),
        ("삭제", "파일에서 사라져요", "bad"),
    ],
    note="HIDDEN까지는 이미 컴파일된 프로그램이 계속 돌아요.",
    desc="Deprecated 수준을 경고에서 오류, 숨김으로 올린 뒤 지우는 순서",
)

part.compare(
    "22-02_consent",
    "동의하는 두 가지 방법",
    [
        ("@OptIn(TrialApi::class)", "main", ["내가 책임져요", "내 함수를 쓰는 사람은 몰라요"]),
        ("@TrialApi", "plan", ["내 함수도 시험용이 돼요", "쓰는 사람도 동의해야 해요"]),
    ],
    note="앱에서는 왼쪽, 라이브러리의 공개 함수에서는 오른쪽이 어울려요.",
    desc="OptIn으로 동의를 끝내는 방법과 표시를 다시 붙여 전파하는 방법",
)

part.compare(
    "22-03_two-ways",
    "이름으로 묻기, 값에게 묻기",
    [
        ("Animal::class", "main", ["코드에 적은 클래스", "컴파일할 때 정해져요"]),
        ("animal::class", "good", ["값의 실제 클래스", "실행해 봐야 알아요"]),
    ],
    note="변수의 타입이 Animal이어도 값이 Cat이면 오른쪽은 Cat이에요.",
    desc="클래스 이름에 붙인 class와 값에 붙인 class의 차이",
)

part.rows(
    "22-03_objects",
    "코드의 조각마다 설명서가 있어요",
    [
        ("KClass<T>", "클래스: Book::class", "main"),
        ("KProperty1<T, V>", "프로퍼티: Book::title", "shared"),
        ("KFunction", "함수: ::println처럼", "plan"),
        ("KType", "타입: typeOf<List<String?>>()", "good"),
    ],
    note="K로 시작하는 이름은 코틀린 리플렉션의 설명서예요.",
    desc="코틀린 리플렉션이 주는 네 가지 설명 객체와 얻는 방법",
)

part.compare(
    "22-03_java",
    "설명서가 두 벌이에요",
    [
        ("Int::class (KClass)", "main", ["코틀린의 말로 적혀요", "Int 하나뿐이에요"]),
        ("Int::class.java (Class)", "rest", ["자바의 말로 적혀요", "int와 Integer가 따로예요"]),
    ],
    note="자바 라이브러리가 Class를 달라고 하면 .java를 붙여요.",
    desc="코틀린의 KClass와 자바의 Class가 Int를 다르게 보는 모습",
)

part.chain(
    "22-04_from-map",
    "이름과 값만 있으면 객체를 만들어요",
    [
        ("생성자 찾기", "primaryConstructor", "main"),
        ("이름 맞추기", "parameters와 맵", "shared"),
        ("부르기", "callBy(…)", "good"),
    ],
    note="리플렉션을 쓰는 JSON 라이브러리가 이런 순서로 일해요.",
    desc="맵의 값을 생성자 매개변수와 이름으로 짝지어 객체를 만드는 순서",
)

part.compare(
    "22-04_jar",
    "기본 설명서와 자세한 설명서",
    [
        ("표준 라이브러리만", "rest", ["simpleName, isInstance", "Book::title로 값 읽기"]),
        ("kotlin-reflect를 더하면", "good", ["memberProperties", "primaryConstructor, callBy"]),
    ],
    note="오른쪽은 JVM에서만 돼요.",
    desc="표준 라이브러리만 있을 때와 kotlin-reflect를 더했을 때 할 수 있는 일",
)

part.pairs(
    "22-04_late",
    "컴파일러가 못 보는 실수들",
    [
        ("값이 모자람", "constructor.call(\"라떼\")", "개수 오류", "bad"),
        ("타입이 다름", "\"count\" to \"둘\"", "타입 오류", "bad"),
        ("private 읽기", "property.get(safe)", "접근 오류", "bad"),
        ("보통 호출", "Order(\"라떼\", \"둘\")", "컴파일 오류", "good"),
    ],
    note="위의 셋은 실행해야 터져요. 테스트가 꼭 필요해요.",
    desc="리플렉션에서 실행 중에야 드러나는 실수와 컴파일러가 잡는 보통 호출",
)

part.compare(
    "22-05_promise",
    "컴파일러는 함수 속을 보지 않아요",
    [
        ("계약이 없으면", "rest", ["name.hasText()가 참", "name은 여전히 String?"]),
        ("계약이 있으면", "good", ["name.isFilled()가 참", "name은 이제 String"]),
    ],
    note="함수가 알아낸 사실을 부른 쪽에 알려 주는 쪽지예요.",
    desc="계약이 없는 함수와 있는 함수를 부른 뒤 변수의 타입이 달라지는 모습",
)

part.pairs(
    "22-05_kinds",
    "자주 쓰는 약속 세 가지",
    [
        ("참을 돌려주면", "returns(true) implies (…)", "isFilled", "main"),
        ("무사히 끝나면", "returns() implies (…)", "requirePaid", "main"),
        ("몇 번 부르나", "callsInPlace(block, …)", "logged", "good"),
    ],
    note="앞의 둘은 타입을 좁히고, 마지막은 val 초기화를 도와요.",
    desc="조건부 반환, 정상 종료, 람다 호출 횟수를 적는 세 가지 계약",
)

part.chain(
    "22-05_lie",
    "틀린 약속은 실행 중에 터져요",
    [
        ("약속", "참이면 null 아님", "main"),
        ("본문", "늘 true", "bad"),
        ("컴파일러", "약속을 믿어요", "rest"),
        ("실행", "NPE", "bad"),
    ],
    note="약속과 본문이 맞는지는 쓰는 사람이 책임져요.",
    desc="거짓 계약을 컴파일러가 믿어 실행 중 널 포인터 예외가 나는 과정",
)

part.rows(
    "22-06_three",
    "코드를 다루는 코드, 세 가지",
    [
        ("리플렉션", "실행 중에 들여다봐요", "main"),
        ("KSP", "컴파일 전에 새 파일을 써요", "shared"),
        ("컴파일러 플러그인", "컴파일 도중에 코드를 바꿔요", "plan"),
    ],
    note="아래로 갈수록 할 수 있는 일이 많고, 만들기도 어려워요.",
    desc="리플렉션, KSP, 컴파일러 플러그인이 일하는 때와 하는 일",
)

part.chain(
    "22-06_when",
    "일하는 때가 달라요",
    [
        ("소스", "KSP가 읽고 써요", "shared"),
        ("컴파일", "플러그인이 바꿔요", "plan"),
        ("실행", "리플렉션이 물어요", "main"),
    ],
    note="앞에서 할수록 실수를 일찍 알고, 실행이 가벼워요.",
    desc="소스, 컴파일, 실행 단계에서 각각 일하는 메타프로그래밍 도구",
)

part.branch(
    "22-06_choose",
    "먼저 안 쓸 수 있는지 봐요",
    "무엇이 필요한가요?",
    [
        ("보통 코드", "클래스 몇 개뿐", "손으로 적어요", "good"),
        ("리플렉션", "실행 중에 정해져요", "JVM에서만", "main"),
        ("KSP", "새 코드가 필요", "여러 플랫폼", "shared"),
        ("플러그인", "있는 코드를 바꿈", "만든 것을 써요", "plan"),
    ],
    note="직접 만드는 것은 앞의 세 가지로 안 될 때뿐이에요.",
    desc="필요한 일에 따라 보통 코드, 리플렉션, KSP, 플러그인 가운데 고르기",
)

part.compare(
    "22-07_views",
    "같은 파일, 다른 설명",
    [
        ("자바 리플렉션", "rest", ["greet(String)", "greet$default(…)", "save(Continuation)"]),
        ("코틀린 메타데이터", "good", ["to에 기본값이 있어요", "save는 suspend예요", "name은 String?이에요"]),
    ],
    note="오른쪽은 @Metadata 안에 따로 적혀 있어요.",
    desc="자바 리플렉션이 보는 메서드와 코틀린 메타데이터가 아는 사실의 차이",
)

part.chain(
    "22-07_flow",
    "컴파일러가 적고, 도구가 읽어요",
    [
        ("컴파일러", "@Metadata를 붙여요", "main"),
        ("클래스 파일", "d1, d2, mv", "rest"),
        ("읽는 쪽", "reflect와 도구들", "good"),
    ],
    note="다른 모듈의 코틀린 코드도 이 설명을 읽고 컴파일해요.",
    desc="컴파일러가 메타데이터를 클래스 파일에 적고 여러 도구가 읽는 흐름",
)

part.rows(
    "22-99_map",
    "22 파트를 네 줄로",
    [
        ("어노테이션", "붙이는 것과 읽는 것은 달라요", "main"),
        ("리플렉션", "실행 중에 구조를 물어요", "shared"),
        ("계약", "아는 것을 컴파일러에 알려요", "good"),
        ("메타프로그래밍", "일하는 때를 골라요", "plan"),
    ],
    note="네 가지 모두 코드가 코드를 설명하는 방법이에요.",
    desc="어노테이션, 리플렉션, 계약, 메타프로그래밍의 한 줄 정리",
)

part.pairs(
    "22-03_same",
    "값이 Cat일 때, 물음마다 답이 달라요",
    [
        ("하위 클래스도", "pet is Animal", "true", "good"),
        ("카드로 물어도", "Animal::class.isInstance(pet)", "true", "good"),
        ("정확히 같은지", "pet::class == Animal::class", "false", "bad"),
        ("정확히 같은지", "pet::class == Cat::class", "true", "good"),
    ],
    note="종류를 가릴 때는 is나 isInstance를 써요.",
    desc="is, isInstance, 클래스끼리의 비교가 하위 클래스 값에 주는 답",
)

part.chain(
    "22-04_first",
    "비싼 것은 처음 한 번이에요",
    [
        ("처음 묻기", "@Metadata를 풀어요", "bad"),
        ("카드", "찾아서 담아 둬요", "main"),
        ("다시 묻기", "담아 둔 것을 써요", "good"),
    ],
    note="앱이 켜지는 길목에서 많이 부르면 켜지는 시간이 늘어요.",
    desc="첫 리플렉션 호출은 메타데이터를 풀어 느리고 그 뒤는 담아 둔 것을 쓰는 흐름",
)

part.compare(
    "22-05_instead",
    "약속 대신 값을 돌려줘요",
    [
        ("requirePaid(payment)", "plan", ["계약을 적어야 해요", "거짓이어도 컴파일돼요"]),
        ("paid(payment): Paid", "good", ["타입이 곧 약속이에요", "거짓을 적을 수 없어요"]),
    ],
    note="오른쪽으로 바꿀 수 있으면 계약이 필요 없어요.",
    desc="계약을 적은 검사 함수와 좁혀진 값을 돌려주는 함수의 차이",
)

part.rows(
    "22-07_versions",
    "얼마나 앞선 파일까지 읽을까요",
    [
        ("같은 판, 한 판 뒤", "엄격하게도, 느슨하게도 읽어요", "good"),
        ("두 판 뒤부터", "느슨하게만 읽어요", "shared"),
        ("느슨하게 읽은 것", "다시 쓸 수 없어요", "bad"),
    ],
    note="모르는 내용을 빠뜨린 채 덮어쓰지 않으려는 규칙이에요.",
    desc="메타데이터 판의 차이에 따라 엄격한 읽기와 느슨한 읽기가 되는 범위",
)

part.chain(
    "22-99_load",
    "글이 객체가 되기까지",
    [
        ("글", "이름 = 거실", "rest"),
        ("맵", "이름표와 글자", "shared"),
        ("짝", "매개변수와 값", "main"),
        ("객체", "callBy", "good"),
    ],
    note="스티커는 세 번째 걸음에서 이름표를 알려 줘요.",
    desc="설정 글을 맵으로 나누고 매개변수와 짝지어 객체로 만드는 네 걸음",
)

part.compare(
    "22-01_missed",
    "getter만 보는 도구라면",
    [
        ("@Email val email", "bad", ["매개변수와 필드에 붙어요", "도구는 아무것도 못 봐요"]),
        ("@get:Email val email", "good", ["getter에 붙어요", "도구가 읽고 검사해요"]),
    ],
    note="오류도 경고도 없이 검사만 빠지는 것이 무서운 점이에요.",
    desc="getter만 보는 자바 도구가 자리를 적지 않은 어노테이션을 놓치는 모습",
)
