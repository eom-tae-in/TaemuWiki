from kotlin_figure import Part

part = Part("11_null_안전성")

part.chain(
    "11-09_doors",
    "null은 문 앞에서 걸려요",
    [
        ("자바", "null을 보내요", "rest"),
        ("문 앞의 검사", "null이면 멈춰요", "bad"),
        ("함수 본문", "마음 놓고 써요", "good"),
    ],
    note="문을 지난 뒤에는 다시 확인하지 않아요.",
    desc="자바가 보낸 null이 함수 첫머리의 검사에서 걸리고 본문은 확인 없이 쓰는 모습",
)

part.rows(
    "11-09_who-gets-a-check",
    "밖에서 부를 수 있는 문에만 있어요",
    [
        ("fun f(a: String)", "검사 있음", "main"),
        ("internal fun", "검사 있음", "main"),
        ("private fun", "검사 없음", "rest"),
        ("a: String?", "검사 없음", "rest"),
        ("a: Int", "검사 없음", "rest"),
    ],
    note="private은 코틀린만 부르니 컴파일러가 이미 확인했어요.",
    desc="함수의 공개 범위와 매개변수 타입에 따라 null 검사가 생기는지 정리한 표",
)

part.compare(
    "11-09_checks-off",
    "검사를 끄면 null이 더 멀리 가요",
    [
        ("켜져 있을 때", "good", ["들어온 줄에서 멈춰요", "무엇이 null인지 적혀요"]),
        ("껐을 때", "bad", ["쓰는 줄까지 가요", "null! 같은 값이 저장돼요"]),
    ],
    note="줄어든 것은 클래스 파일 119바이트였어요.",
    desc="null 검사를 켰을 때와 껐을 때 실패가 드러나는 자리의 비교",
)
