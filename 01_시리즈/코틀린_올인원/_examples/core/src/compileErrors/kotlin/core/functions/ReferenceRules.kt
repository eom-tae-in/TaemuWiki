// 노트: 12-07_함수_참조
package core.functions.errors

// region reference-rules
fun show(value: Int): String = "정수 $value"
fun show(value: String): String = "글자 $value"

fun referenceRules() {
    val which = ::show // ❌ 컴파일 오류(OVERLOAD_RESOLUTION_AMBIGUITY)
    val length: (Int) -> Int = String::length // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
}
// endregion
