// 노트: 10-02_타입_계층(Any,_Unit,_Nothing)
package core.types

// region any
fun kindOf(value: Any?): String = when (value) {
    null -> "null"
    is Int -> "정수 $value"
    is String -> "문자열 $value"
    else -> "그 밖의 값 $value"
}

val mixedBag: List<Any?> = listOf(1, "둘", null, 4.0)
// endregion

// region unit
fun greetTo(name: String, out: StringBuilder) {
    out.append("안녕, ").append(name)
}

fun unitIsAValue(): String {
    val result: Unit = greetTo("민지", StringBuilder())
    return "결과: $result"
}

fun <T> runTwice(action: () -> T): List<T> = listOf(action(), action())
// endregion

// region nothing
fun fail(message: String): Nothing = throw IllegalStateException(message)

fun portOf(text: String?): Int {
    val value: String = text ?: fail("포트가 비어 있어요")
    return value.toIntOrNull() ?: fail("숫자가 아니에요: $value")
}
// endregion

// region nothing-fits-everywhere
fun nothingFitsEverywhere(flag: Boolean): Int {
    val number: Int = if (flag) 1 else throw IllegalArgumentException("flag가 거짓이에요")
    val emptyNumbers: List<Int> = emptyList<Nothing>()
    val emptyNames: List<String> = emptyList<Nothing>()
    val missing: String? = null
    return number + emptyNumbers.size + emptyNames.size + (missing?.length ?: 0)
}
// endregion

// region subtype-not-subclass
fun lengthOrZero(text: String?): Int = text?.length ?: 0

fun joinAll(values: List<Any>): String = values.joinToString("+")

fun subtypeNotSubclass(): List<Any> {
    val name: String = "코틀린"
    val names: List<String> = listOf("가", "나")
    return listOf(
        lengthOrZero(name),   // String은 String?의 서브타입
        joinAll(names),       // List<String>은 List<Any>의 서브타입
    )
}
// endregion

// region common-supertype
fun commonSupertypes(flag: Boolean): List<String> {
    val sameKind = if (flag) 1 else 2             // Int
    val withNull = if (flag) 1 else null          // Int?
    val withThrow = if (flag) 1 else error("끝")   // Int
    val mixed = if (flag) 1 else "하나"            // Int와 String의 공통 상위 타입
    return listOf("${sameKind + 1}", "${withNull?.plus(1)}", "${withThrow + 1}", mixed.toString())
}
// endregion
