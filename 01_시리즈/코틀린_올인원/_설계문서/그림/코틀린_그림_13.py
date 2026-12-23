from kotlin_figure import Part

part = Part("13_클래스와_객체")

part.rows(
    "13-12_five-shapes",
    "없는 것은 있는 것으로 지어요",
    [
        ("data class", "메서드를 대신 써 줘요", "main"),
        ("object", "하나뿐인 객체와 INSTANCE", "good"),
        ("companion", "안쪽 클래스와 Companion", "shared"),
        ("기본값", "빈칸을 채우는 $default", "plan"),
        ("value class", "안의 값만 남아요", "now"),
    ],
    note="JVM이 아는 것은 클래스, 필드, 메서드뿐이에요.",
    desc="코틀린의 다섯 가지 클래스 문법이 JVM에서 무엇으로 바뀌는지",
)

part.compare(
    "13-12_companion-split",
    "companion은 함수와 값이 떨어져 살아요",
    [
        ("Ticket", "main", ["static PRICE = 9000", "static sold", "static Companion"]),
        ("Ticket$Companion", "shared", ["issue()", "필드는 없어요"]),
    ],
    note="issue()는 숨은 다리를 건너 sold를 고쳐요.",
    desc="companion의 값은 바깥 클래스의 static 필드로, 함수는 안쪽 클래스로 나뉜 모습",
)

part.chain(
    "13-12_mask",
    "빠진 인자는 숫자 하나로 알려요",
    [
        ("부르는 쪽", "120, 0, 표시 2", "main"),
        ("resize$default", "2번째를 채워요", "plan"),
        ("resize", "120, 24", "good"),
    ],
    note="표시 2는 이진수 10, 두 번째 인자가 빠졌다는 뜻이에요.",
    desc="기본 인자를 뺀 호출이 표시 숫자와 함께 default 메서드를 거쳐 진짜 함수로 가는 모습",
)
