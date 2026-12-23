// 노트: 12-03_지역_함수·infix·tailrec
package core.functions.errors

// region infix-tailrec-rules
infix fun join(a: String): String = a // ❌ 컴파일 오류(INAPPLICABLE_INFIX_MODIFIER)

fun outer(): Int {
    fun helper(): Int = 1
    return helper()
}

fun other(): Int = helper() // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
// endregion
