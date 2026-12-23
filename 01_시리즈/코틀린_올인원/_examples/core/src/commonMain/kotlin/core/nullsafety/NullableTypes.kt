// 노트: 11-02_nullable_타입
package core.nullsafety

// region basic
fun initialOf(name: String?): String {
    if (name == null) return "?"
    return name.take(1).uppercase()          // 여기서부터 name은 String이다
}
// endregion

// region subtype
fun greet(name: String?): String = if (name == null) "안녕, 손님" else "안녕, $name"

fun subtypeDemo(): List<String> {
    val sure: String = "다온"
    val maybe: String? = sure                // String은 String?의 서브타입이라 그대로 들어간다
    return listOf(greet(sure), greet(maybe), greet(null))
}
// endregion

// region where-is-the-mark
fun whereIsTheMark(): List<Any?> {
    val someMissing: List<Int?> = listOf(1, null)            // 목록은 있고, 원소가 없을 수 있다
    val noList: List<Int>? = null                            // 목록 자체가 없을 수 있다
    val mayFail: (String) -> Int? = { it.toIntOrNull() }     // 함수는 있고, 결과가 없을 수 있다
    val noFunction: ((String) -> Int)? = null                // 함수 자체가 없을 수 있다
    return listOf(someMissing.size, noList?.size, mayFail("일"), noFunction?.invoke("1"))
}
// endregion

// region nullable-receiver
fun nullableReceiver(): List<Any> {
    val missing: String? = null
    return listOf(
        missing.isNullOrBlank(),
        missing.orEmpty().length,
        missing.toString(),                  // "null"이라는 네 글자
        "이름: $missing",
    )
}
// endregion

// region three-states
fun consentLabel(agreed: Boolean?): String = when (agreed) {
    true -> "동의함"
    false -> "거절함"
    null -> "아직 묻지 않음"
}

fun maySendMail(agreed: Boolean?): Boolean = agreed == true
// endregion
