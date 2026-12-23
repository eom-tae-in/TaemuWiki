// 컴파일되지 않아야 하는 예제. "// ❌ 컴파일 오류(진단)" 표시가 붙은 줄에서만, 그 진단으로 실패해야 한다.
// 노트: 09-08_return·break·continue와_레이블 §9
package core.basics.errors

fun keep(action: () -> Unit) = action

// region jump-rules
fun jumpRules(numbers: List<Int>) {
    for (number in numbers) {
        keep { if (number == 3) break } // ❌ 컴파일 오류(BREAK_OR_CONTINUE_JUMPS_ACROSS_FUNCTION_BOUNDARY)
        keep { return } // ❌ 컴파일 오류(RETURN_NOT_ALLOWED)
    }
    break // ❌ 컴파일 오류(BREAK_OR_CONTINUE_OUTSIDE_A_LOOP)
}
// endregion
