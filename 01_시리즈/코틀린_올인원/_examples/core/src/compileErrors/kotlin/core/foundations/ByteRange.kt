// 컴파일되지 않아야 하는 예제. "// ❌ 컴파일 오류(진단)" 표시가 붙은 줄에서만, 그 진단으로 실패해야 한다.
// 노트: 01-02_비트·바이트와_숫자_표현 §9
package core.foundations.errors

// region byte-literal
val fits: Byte = 127
val tooBig: Byte = 128 // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
// endregion
