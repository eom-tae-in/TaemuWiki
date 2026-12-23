from kotlin_figure import Part

part = Part("18_컬렉션과_데이터_처리")

part.compare(
    "18-13_two-to-one",
    "코틀린의 둘이 JVM에서는 하나예요",
    [
        ("코틀린이 보는 것", "main", ["List: 읽기만 해요", "MutableList: 고쳐요"]),
        ("자바가 보는 것", "bad", ["java.util.List 하나", "add가 언제나 보여요"]),
    ],
    note="읽기 전용은 컴파일러의 약속이에요. 실행할 때는 없어요.",
    desc="코틀린의 List와 MutableList가 자바에서는 같은 java.util.List로 보이는 차이",
)

part.branch(
    "18-13_java-adds",
    "자바가 add를 부르면 진짜 목록이 답해요",
    "무엇을 넘겼나요?",
    [
        ("그대로 늘어나요", "안쪽 가변 목록", "내 목록이 바뀌어요", "bad"),
        ("실행 중에 멈춰요", "listOf(…)", "add는 안 돼요", "shared"),
        ("사본만 바뀌어요", "toList()", "내 것은 그대로", "good"),
    ],
    note="넘기는 타입이 아니라 넘긴 객체가 결과를 정해요.",
    desc="자바가 목록에 더하려 할 때 넘긴 객체의 종류에 따라 갈리는 결과",
)

part.chain(
    "18-13_marker",
    "is MutableList는 꼬리표를 봐요",
    [
        ("List인가요?", "아니면 false", "rest"),
        ("코틀린 꼬리표?", "없으면 true", "bad"),
        ("가변 꼬리표?", "있으면 true", "good"),
    ],
    note="자바의 목록에는 꼬리표가 없어서 늘 true예요.",
    desc="MutableList인지 검사할 때 확인하는 세 가지 질문의 순서",
)
