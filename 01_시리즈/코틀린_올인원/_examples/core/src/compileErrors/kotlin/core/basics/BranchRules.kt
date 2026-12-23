// 컴파일되지 않아야 하는 예제. "// ❌ 컴파일 오류(진단)" 표시가 붙은 줄에서만, 그 진단으로 실패해야 한다.
// 노트: 09-06_if와_when §9
package core.basics.errors

enum class Signal { RED, YELLOW, GREEN }

// region branch-rules
fun branchRules(signal: Signal, score: Int) {
    val label = if (score > 90) "A" // ❌ 컴파일 오류(INVALID_IF_AS_EXPRESSION)
    val action = when (signal) { // ❌ 컴파일 오류(NO_ELSE_IN_WHEN)
        Signal.RED -> "멈춰요"
        Signal.GREEN -> "가요"
    }
    when (score) {
        1, 2 if signal == Signal.RED -> println("?") // ❌ 컴파일 오류(COMMA_IN_WHEN_CONDITION_WITH_WHEN_GUARD)
    }
}
// endregion
