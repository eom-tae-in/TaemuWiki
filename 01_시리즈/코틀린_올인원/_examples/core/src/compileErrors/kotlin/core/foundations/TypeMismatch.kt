// 컴파일되지 않아야 하는 예제. "// ❌ 컴파일 오류(진단)" 표시가 붙은 줄에서만, 그 진단으로 실패해야 한다.
// 노트: 03-02_타입_기초 §9
package core.foundations.errors

// region type-mismatch
fun typeErrors(count: Int): Long {
    val text: String = count // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
    val sum = 3 + "4" // ❌ 컴파일 오류(NONE_APPLICABLE)
    val big: Long = count // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
    return big
}
// endregion
