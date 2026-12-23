// 노트: 11-06_제네릭과_nullability
package core.nullsafety.errors

// region generic-null-rules
fun <T> asAny(value: T): Any = value // ❌ 컴파일 오류(RETURN_TYPE_MISMATCH)

fun <T : Any> firstOrNone(values: List<T>): T? = values.firstOrNull()

fun callWithNulls(answers: List<Int?>): Int? =
    firstOrNone(answers) // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
// endregion
