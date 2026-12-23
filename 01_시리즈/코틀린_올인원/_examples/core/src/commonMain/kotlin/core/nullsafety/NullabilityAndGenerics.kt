// 노트: 11-06_제네릭과_nullability
package core.nullsafety

// region t-may-be-null
fun <T> firstOr(values: List<T>, fallback: T): T =
    if (values.isEmpty()) fallback else values[0]

fun tMayBeNull(): List<Any?> {
    val sure: String = firstOr(listOf("가"), "없음")          // T는 String
    val maybe: String? = firstOr(listOf(null, "나"), "없음")  // T는 String?
    return listOf(sure, maybe)
}
// endregion

// region upper-bound
fun <T : Any> firstOrNone(values: List<T>): T? =         // T에는 null이 못 들어온다
    if (values.isEmpty()) null else values[0]            // 그래서 null은 "비었다"는 뜻 하나뿐이다
// endregion

// region definitely-non-null
fun <T> orElse(value: T, fallback: T & Any): T & Any = value ?: fallback

fun definitelyNonNull(): Int {
    val memo: String? = null
    return orElse(memo, "메모 없음").length                // 결과가 String이라 바로 쓴다
}
// endregion

// region ambiguous-map
fun ambiguousMap(): List<Any?> {
    val nicknames: Map<String, String?> = mapOf("다온" to null, "하람" to "람")
    return listOf(
        nicknames["다온"],                    // 키는 있고 값이 null
        nicknames["지우"],                    // 키가 없음
        "다온" in nicknames,
        "지우" in nicknames,
    )
}
// endregion

// region collections
fun collections(): List<Any> {
    val answers: List<Int?> = listOf(3, null, 5)
    val none: List<Int>? = null
    return listOf(
        answers.filterNotNull().sum(),
        listOf("1", "둘", "3").mapNotNull { it.toIntOrNull() },
        listOfNotNull("제목", null, "본문"),
        none.orEmpty().size,
    )
}
// endregion

// region ambiguous-first
fun ambiguousFirst(): List<Any?> {
    val answers = listOf(null, 5)
    val empty = emptyList<Int?>()
    return listOf(answers.firstOrNull(), empty.firstOrNull(), answers.isEmpty(), empty.isEmpty())
}
// endregion
