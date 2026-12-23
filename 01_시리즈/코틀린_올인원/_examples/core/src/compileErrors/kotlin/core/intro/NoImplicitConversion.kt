// 컴파일되지 않아야 하는 예제. "// ❌ 컴파일 오류(진단)" 표시가 붙은 줄에서만, 그 진단으로 실패해야 한다.
// 노트: 07-03_코틀린의_설계_철학 §4
package core.intro.errors

// region no-implicit-conversion
val count: Int = 3
val asLong: Long = count // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
val asDouble: Double = count // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
val converted: Long = count.toLong()
// endregion
