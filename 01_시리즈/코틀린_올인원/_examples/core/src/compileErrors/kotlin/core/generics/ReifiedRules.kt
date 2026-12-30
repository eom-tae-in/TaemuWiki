// 노트: 15-06_reified_타입_매개변수
package core.generics.errors

// region reified-rules
fun <reified T> plain(value: Any): Boolean = value is T // ❌ 컴파일 오류(REIFIED_TYPE_PARAMETER_NO_INLINE)

inline fun <reified T> countOf(items: List<Any>): Int = items.count { it is T }

fun <T> relay(items: List<Any>): Int = countOf<T>(items) // ❌ 컴파일 오류(TYPE_PARAMETER_AS_REIFIED)

inline fun <reified T> make(): T = T() // ❌ 컴파일 오류(TYPE_PARAMETER_IS_NOT_AN_EXPRESSION)
// endregion
