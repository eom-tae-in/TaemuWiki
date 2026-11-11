// 컴파일되지 않아야 하는 예제. "// ❌ 컴파일 오류(진단)" 표시가 붙은 줄에서만, 그 진단으로 실패해야 한다.
// 노트: 03-06_상태_머신_기초 §9
package core.foundations.errors

enum class Light { RED, YELLOW, GREEN }

// region non-exhaustive-when
fun nextLight(light: Light): Light = when (light) { // ❌ 컴파일 오류(NO_ELSE_IN_WHEN)
    Light.RED -> Light.GREEN
    Light.GREEN -> Light.YELLOW
    // YELLOW를 빠뜨렸다
}
// endregion
