from kotlin_figure import Part

part = Part("10_타입_시스템")

part.rows(
    "10-08_hidden-types",
    "컴파일러만 쓰는 타입이 있어요",
    [
        ("String!", "자바에서 왔어요. null일 수도 있어요", "bad"),
        ("Named & Priced", "둘 다예요", "main"),
        ("T & Any", "T인데 null은 아니에요", "good"),
        ("정수 리터럴", "아직 크기를 안 정했어요", "plan"),
    ],
    note="코드에 적을 수 있는 것은 T & Any 하나예요.",
    desc="유연한 타입, 교차 타입, 확실히 null이 아닌 타입, 정수 리터럴 타입의 뜻",
)

part.chain(
    "10-08_flexible-range",
    "String!는 두 타입 사이의 범위예요",
    [
        ("String", "아래 끝", "good"),
        ("String!", "그 사이 어디든", "bad"),
        ("String?", "위 끝", "main"),
    ],
    note="양쪽으로 다 넣을 수 있어서 편하고, 그래서 위험해요.",
    desc="플랫폼 타입이 String과 nullable String 사이의 범위라는 그림",
)

part.pairs(
    "10-08_literal-follows",
    "숫자 1은 옆자리를 보고 크기를 정해요",
    [
        ("혼자", "listOf(1, 2)", "List<Int>", "rest"),
        ("Long 옆", "listOf(1, 2L)", "List<Long>", "main"),
        ("Byte 옆", "listOf(1, small)", "List<Byte>", "main"),
        ("이름이 붙은 뒤", "val copied: Long = count", "오류", "bad"),
    ],
    note="리터럴일 때만 움직여요. 변수에 담으면 Int로 굳어요.",
    desc="정수 리터럴이 함께 있는 값의 타입에 맞춰 정해지는 네 가지 경우",
)
