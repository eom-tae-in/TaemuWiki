from kotlin_figure import Part

part = Part("23_실험적_언어_기능")

part.pairs(
    "23-01_expected",
    "대괄호는 하나, 받는 자리가 종류를 정해요",
    [
        ("정한 것 없음", 'val fruits = ["귤", "배", "감"]', "List", "main"),
        ("Set 자리", "val scores: Set<Int> = [90, 80, 90]", "Set", "plan"),
        ("MutableList 자리", "val todo: MutableList<String> = []", "MutableList", "plan"),
        ("IntArray 자리", "val prices: IntArray = [4500, 5000]", "IntArray", "plan"),
    ],
    note="왼쪽에 적은 타입을 보고 골라요.",
    desc="같은 대괄호 리터럴이 받는 자리의 타입에 따라 List, Set, MutableList, IntArray가 되는 모습",
)

part.chain(
    "23-01_translate",
    "컴파일러가 고쳐 읽는 순서",
    [
        ("받는 타입 확인", "Basket", "main"),
        ("of 찾기", "operator fun of", "plan"),
        ("부르기", 'Basket.of("귤", "빵")', "good"),
    ],
    note="of가 없으면 List를 만들어 넣을 수 있는지만 봐요.",
    desc="컬렉션 리터럴을 받는 타입의 of 함수 호출로 바꾸는 순서",
)

part.branch(
    "23-01_ambiguous",
    "후보가 둘이면 고르지 않아요",
    "show([1, 2])",
    [
        ("", "show(List<Int>)", "넣을 수 있어요", "shared"),
        ("", "show(Set<Int>)", "넣을 수 있어요", "shared"),
    ],
    note="어느 쪽도 더 맞지 않아서 컴파일 오류예요.",
    desc="List와 Set을 받는 오버로드가 함께 있으면 리터럴이 모호해지는 모습",
)

part.compare(
    "23-02_object",
    "companion object와 companion 블록",
    [
        ("companion object", "shared", ["객체가 하나 만들어져요", "값으로 넘길 수 있어요", "인터페이스를 구현할 수 있어요"]),
        ("companion { }", "main", ["객체가 없어요", "이름으로 부르기만 해요", "JVM에서는 static이에요"]),
    ],
    note="객체가 필요 없다면 블록이 더 단순해요.",
    desc="companion object와 companion 블록이 다른 점 세 가지",
)

part.chain(
    "23-02_lookup",
    "Menu.first()를 찾는 순서",
    [
        ("블록", "companion { }", "good"),
        ("확장", "companion fun", "main"),
        ("객체", "companion object", "shared"),
    ],
    note="먼저 찾은 것을 써요. 객체의 것은 Menu.Companion으로 불러요.",
    desc="타입 이름으로 부른 함수를 블록, companion 확장, companion object 순서로 찾는 과정",
)

part.rows(
    "23-02_jvm",
    "컴파일하면 어디로 갈까요",
    [
        ("블록의 함수", "Temperature 클래스의 static 메서드", "main"),
        ("블록의 프로퍼티", "private static 필드와 static getter", "main"),
        ("companion 확장", "파일 클래스(…Kt)의 static 메서드", "plan"),
    ],
    note="Temperature$Companion이라는 클래스는 생기지 않아요.",
    desc="companion 블록과 확장이 JVM 클래스 파일에서 놓이는 자리",
)

part.compare(
    "23-03_kinds",
    "value class가 두 종류로 나뉘어요",
    [
        ("인라인 (@JvmInline)", "shared", ["값 하나만 담아요", "되도록 벗겨져 다녀요", "안정 기능"]),
        ("전체(full)", "main", ["값을 여럿 담아요", "지금은 보통 객체예요", "실험 기능"]),
    ],
    note="둘 다 '누구인지'가 아니라 '무슨 값인지'로만 비교해요.",
    desc="인라인 value class와 전체 value class의 차이",
)

part.rows(
    "23-03_compare",
    "data class에서 빠지는 것",
    [
        ("=== 비교", "금지돼요. 같은 객체인지 물을 수 없어요", "bad"),
        ("copy()", "만들어 주지 않아요", "rest"),
        ("componentN()", "만들어 주지 않아요. 이름으로 꺼내요", "rest"),
        ("equals, toString", "그대로 만들어 줘요", "good"),
    ],
    note="var도 못 써요. 값은 만들 때 정해져요.",
    desc="data class와 견줘 전체 value class에 없는 것과 있는 것",
)

part.chain(
    "23-03_stages",
    "value class가 가는 길",
    [
        ("인라인", "값 하나, 벗겨서 저장", "shared"),
        ("전체 value", "값 여럿, 보통 객체", "main"),
        ("Valhalla", "JVM이 값으로 다뤄요", "plan"),
    ],
    note="첫 화살표는 서명이 바뀌고, 둘째는 그대로 이어지도록 설계했어요.",
    desc="인라인 value class, 전체 value class, JVM의 Valhalla 값 클래스로 이어지는 세 단계",
)

part.compare(
    "23-04_order-name",
    "순서로 꺼내기와 이름으로 꺼내기",
    [
        ("val (price, menu) = order", "bad", ["첫째 칸을 price에 넣어요", "price가 '라떼'가 돼요"]),
        ("(val price, val menu) = order", "good", ["이름이 price인 것을 찾아요", "price는 4500이에요"]),
    ],
    note="val이 괄호 밖이면 순서, 안이면 이름이에요.",
    desc="같은 이름으로 꺼내도 순서 방식과 이름 방식의 결과가 다른 모습",
)

part.pairs(
    "23-04_forms",
    "2.5.0의 네 가지 모양",
    [
        ("이름", "(val price, val menu) = order", "order.price", "main"),
        ("이름 바꾸기", "(val name = menu) = order", "order.menu", "main"),
        ("순서", "val [start, end] = range", "component1()", "plan"),
        ("예전 모양", "val (start, end) = range", "component1()", "rest"),
    ],
    note="예전 모양은 앞으로 이름 방식으로 뜻이 바뀔 예정이에요.",
    desc="구조 분해의 네 가지 문법과 각각이 실제로 부르는 것",
)

part.chain(
    "23-04_modes",
    "옮겨 가는 세 걸음",
    [
        ("only-syntax", "2.5.0의 기본", "good"),
        ("name-mismatch", "뜻이 바뀔 곳을 경고", "shared"),
        ("complete", "괄호가 이름이 돼요", "plan"),
    ],
    note="다음 걸음이 언제 기본이 되는지는 아직 정해지지 않았어요.",
    desc="이름 기반 구조 분해의 컴파일러 모드 세 가지와 옮겨 가는 순서",
)

part.chain(
    "23-05_lost",
    "만들고 버린 장바구니",
    [
        ("cart", "빈 장바구니", "rest"),
        ('cart.add("귤")', "새것을 만들어요", "main"),
        ("안 받음", "새것이 사라져요", "bad"),
        ("cart", "아직도 비었어요", "rest"),
    ],
    note="검사기는 셋째 칸을 찾아 경고해요.",
    desc="불변 장바구니의 add 결과를 받지 않아 귤이 사라지는 과정",
)

part.rows(
    "23-05_modes",
    "어디까지 검사할까요",
    [
        ("check (기본)", "표시가 있는 함수만. 표준 라이브러리 대부분이 들어요", "main"),
        ("full", "우리 프로젝트의 함수까지 다", "plan"),
        ("disable", "검사하지 않아요", "rest"),
    ],
    note="라이브러리를 만든다면 full이 쓰는 쪽에도 도움이 돼요.",
    desc="미사용 반환값 검사기의 세 가지 모드",
)

part.branch(
    "23-05_choose",
    "경고를 만났을 때",
    "버린 값이 필요한가요?",
    [
        ("받아서 써요", "필요해요", "val next = cart.add(…)", "good"),
        ("일부러 버려요", "여기서만 아니에요", "val _ = cart.add(…)", "shared"),
        ("함수에 표시해요", "늘 아니에요", "@IgnorableReturnValue", "plan"),
    ],
    note="첫째 갈래가 이 검사기가 있는 까닭이에요.",
    desc="미사용 반환값 경고를 받았을 때 고르는 세 가지 방법",
)

part.compare(
    "23-06_before-after",
    "타입을 이미 아는 자리예요",
    [
        ("지금", "rest", ["Size.SMALL -> 3000", "Size.LARGE -> 4000"]),
        ("문맥 기반", "main", ["SMALL -> 3000", "LARGE -> 4000"]),
    ],
    note="when (size)의 size가 Size이니 어디서 찾을지 정해져 있어요.",
    desc="when 가지에서 Size 접두사를 쓰는 지금 방식과 생략하는 문맥 기반 방식",
)

part.chain(
    "23-06_last",
    "이름을 찾는 순서",
    [
        ("지역, 클래스", "가까운 곳부터", "rest"),
        ("import, 기본", "파일이 불러온 것", "rest"),
        ("받는 타입 안", "Size의 SMALL", "main"),
    ],
    note="새로 생긴 자리는 맨 끝이에요. 이미 되던 코드의 뜻은 그대로예요.",
    desc="이름을 지역에서 import로, 마지막에 기대하는 타입 안에서 찾는 순서",
)

part.pairs(
    "23-06_places",
    "타입이 흘러가는 자리와 안 가는 자리",
    [
        ("인자", "price(LARGE)", "돼요", "good"),
        ("== 오른쪽", "usual == SMALL", "돼요", "good"),
        ("== 왼쪽", "SMALL == size", "안 돼요", "bad"),
        ("점 앞", "SMALL.also { println(it) }", "안 돼요", "bad"),
    ],
    note="왼쪽에서 오른쪽으로 읽으며 이미 아는 타입만 써요.",
    desc="문맥 기반 이름 해석이 되는 자리 둘과 안 되는 자리 둘",
)

part.compare(
    "23-07_two-ways",
    "문맥을 건네는 두 가지 길",
    [
        ("문맥에 놓기", "shared", ['context(logger) { order("라떼") }', "블록 안의 호출이 함께 써요", "여러 번 부를 때 좋아요"]),
        ("직접 넘기기", "main", ['order("라떼", logger = logger)', "블록 없이 한 줄이에요", "이 호출에만 쓰여요"]),
    ],
    note="부르는 함수는 같아요. 건네는 방법만 달라요.",
    desc="context 블록으로 문맥을 놓는 방법과 이름 붙인 인자로 직접 넘기는 방법",
)

part.chain(
    "23-07_fill",
    "빈칸을 채우는 순서",
    [
        ("이름으로 준 것", "clock = Clock(10)", "main"),
        ("나머지는 문맥", "logger", "shared"),
        ("부르기", "둘 다 채워졌어요", "good"),
    ],
    note="일부만 직접 주고 나머지는 문맥에 맡겨도 돼요.",
    desc="컨텍스트 매개변수를 명시적 인자로 먼저 채우고 남은 것을 문맥에서 찾는 순서",
)

part.branch(
    "23-07_ambiguous",
    "이름이 갈림길을 정해요",
    "clean()",
    [
        ("Kitchen의 clean", "clean(kitchen = k)", "주방 청소", "main"),
        ("Hall의 clean", "clean(hall = h)", "홀 청소", "plan"),
    ],
    note="이름 없이 부르면 둘 다 맞아서 오류예요.",
    desc="문맥만 다른 두 함수 가운데 하나를 매개변수 이름으로 고르는 모습",
)

part.compare(
    "23-08_signature",
    "실패를 어디에 적을까요",
    [
        ("오늘", "shared", ["load(id): LoadResult", "성공도 실패도 감싸요", "갈래마다 클래스를 만들어요"]),
        ("제안", "main", ["load(): User | NotFound", "성공은 그대로 User", "실패만 옆에 적어요"]),
    ],
    note="오른쪽은 제안서의 문법이에요. 2.5.0에서는 컴파일되지 않아요.",
    desc="sealed 결과로 실패를 표현하는 지금 방식과 오류 합집합 타입 제안의 비교",
)

part.rows(
    "23-08_four",
    "지금 가진 도구의 아쉬운 점",
    [
        ("null", "짧지만 까닭이 사라져요", "shared"),
        ("sealed 결과", "까닭은 남지만 적을 것이 많아요", "shared"),
        ("Result", "무슨 실패인지 타입에 없어요", "shared"),
        ("예외", "반환 타입에 보이지 않아요", "shared"),
    ],
    note="제안은 이 네 가지의 빈자리를 겨눠요.",
    desc="코틀린의 오류 표현 방법 네 가지가 저마다 아쉬운 점",
)

part.chain(
    "23-08_road",
    "제안이 기능이 되는 길",
    [
        ("동기", "KEEP-0441", "good"),
        ("설계 토론", "KEEP-0462, 지금", "main"),
        ("실험", "옵션을 켜고 써요", "rest"),
        ("안정", "그냥 써요", "rest"),
    ],
    note="앞으로 문법과 이름이 바뀌거나, 들어오지 않을 수도 있어요.",
    desc="오류 합집합 타입 제안이 동기와 설계 토론을 지나 실험과 안정으로 가는 길과 지금 위치",
)

part.rows(
    "23-09_doors",
    "실험 기능을 켜는 문은 둘이에요",
    [
        ("새 문법", "컴파일러 옵션 -X…", "main"),
        ("새 함수, 어노테이션", "@OptIn(…)", "plan"),
        ("안정된 뒤", "그냥 써요", "good"),
    ],
    note="오류 메시지가 어느 문인지 알려 줘요.",
    desc="실험 문법은 컴파일러 옵션으로, 실험 API는 OptIn으로 켜는 구분",
)

part.chain(
    "23-09_introduced",
    "매개변수를 늘려도 옛 프로그램이 돌아요",
    [
        ("옛 프로그램", "button(글)", "rest"),
        ("숨긴 함수", "컴파일러가 남겨요", "shared"),
        ("새 함수", "button(글, 색, 너비)", "good"),
    ],
    note="@IntroducedAt이 붙은 매개변수마다 하나씩 남겨요.",
    desc="IntroducedAt이 만든 숨긴 오버로드가 옛 호출을 새 함수로 이어 주는 모습",
)

part.branch(
    "23-09_use",
    "실험 기능, 써도 될까요?",
    "어디에 쓸 코드인가요?",
    [
        ("켜 봐요", "연습, 개인 도구", "바뀌면 고쳐요", "good"),
        ("미뤄요", "팀의 서비스", "되돌릴 계획부터", "shared"),
        ("쓰지 않아요", "공개 라이브러리", "쓰는 쪽도 묶여요", "bad"),
    ],
    note="안정될 때까지의 비용을 누가 치르는지 봐요.",
    desc="실험 기능을 쓸 곳에 따라 켤지 미룰지 정하는 갈림길",
)

part.pairs(
    "23-02_attach",
    "무엇에 붙는 확장일까요",
    [
        ("보통 확장", "fun Temperature.show()", "값 하나", "shared"),
        ("companion 확장", "companion fun Temperature.zero()", "타입 이름", "main"),
    ],
    note="앞에 companion이 붙으면 타입 이름으로 불러요.",
    desc="보통 확장은 값 하나에, companion 확장은 타입 이름에 붙는다는 비교",
)

part.rows(
    "23-02_missing",
    "객체가 없어서 못 하는 것",
    [
        ("this 쓰기", "어느 빵인지 몰라요", "bad"),
        ("값으로 넘기기", "넘겨줄 객체가 없어요", "bad"),
        ("init 적기", "초깃값에만 코드를 둬요", "bad"),
        ("이름으로 부르기", "이것을 하려고 있는 자리예요", "good"),
    ],
    note="위의 셋이 필요하면 companion object를 써요.",
    desc="companion 블록에서 할 수 없는 일 세 가지와 할 수 있는 일",
)

part.pairs(
    "23-03_shape",
    "저장하는 것은 생성자의 val뿐이에요",
    [
        ("바꾸는 값", "var count: Int", "안 돼요", "bad"),
        ("따로 저장", "val area = width * height", "안 돼요", "bad"),
        ("그때 계산", "val area get() = width * height", "돼요", "good"),
    ],
    note="값이 정해진 뒤에는 새로 담을 칸이 없어요.",
    desc="전체 value class에 둘 수 있는 프로퍼티와 없는 프로퍼티",
)

part.branch(
    "23-05_pass",
    "블록의 결과를 보고 정해요",
    '"a".pass { … }',
    [
        ("조용해요", "builder.append(it)", "버려도 되는 함수", "good"),
        ("경고해요", 'it + "b"', "꼭 써야 하는 값", "bad"),
    ],
    note="returnsResultOf 계약이 둘을 이어 줘요.",
    desc="람다의 결과가 버려도 되는 값인지에 따라 바깥 호출의 경고가 달라지는 모습",
)

part.branch(
    "23-08_chain",
    "오류를 만나면 거기서 멈춰요",
    "findUser(2)|.card()",
    [
        ("card()를 불러요", "User", "Card나 NoCard가 돼요", "good"),
        ("부르지 않아요", "NoUser", "그대로 결과가 돼요", "bad"),
    ],
    note="어디에서 멈췄는지 이름으로 남아요.",
    desc="제안된 이어 부르기 연산자가 오류를 만나면 다음 호출을 건너뛰는 모습",
)

part.compare(
    "23-09_const",
    "값이 정해지는 때",
    [
        ("실행할 때", "rest", ["프로그램이 돌면서 계산", "val에 담아요", "어노테이션에 못 넣어요"]),
        ("컴파일할 때", "good", ["미리 계산해 결과만 남김", "const val에 담아요", "어노테이션에 넣어요"]),
    ],
    note="2.5.0에서는 오른쪽으로 옮길 수 있는 계산이 늘었어요.",
    desc="실행할 때 계산하는 값과 컴파일할 때 정해지는 상수의 비교",
)
