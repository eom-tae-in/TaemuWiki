// 컴파일되지 않아야 하는 예제. "// ❌ 컴파일 오류(진단)" 표시가 붙은 줄에서만, 그 진단으로 실패해야 한다.
// 노트: 09-03_기본_타입 §5, §9
package core.basics.errors

// region number-rules
fun numberRules(count: Int) {
    val long: Long = count // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
    val double: Double = 1 // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
    val byte: Byte = 128 // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
    if (count) println("있어요") // ❌ 컴파일 오류(CONDITION_TYPE_MISMATCH)
    println('7' == 7) // ❌ 컴파일 오류(EQUALITY_NOT_APPLICABLE)
}
// endregion
