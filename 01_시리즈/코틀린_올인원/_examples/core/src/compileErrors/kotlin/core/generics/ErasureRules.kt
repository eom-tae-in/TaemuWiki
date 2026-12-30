// 노트: 15-05_타입_소거
package core.generics.errors

// region erasure-rules
fun isWords(value: Any): Boolean = value is List<String> // ❌ 컴파일 오류(CANNOT_CHECK_FOR_ERASED)

fun <T> isKind(value: Any): Boolean = value is T // ❌ 컴파일 오류(CANNOT_CHECK_FOR_ERASED)

fun isList(value: Any): Boolean = value is List // ❌ 컴파일 오류(NO_TYPE_ARGUMENTS_ON_RHS)
// endregion
