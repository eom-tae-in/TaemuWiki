// 컴파일되지 않아야 하는 예제. "// ❌ 컴파일 오류(진단)" 표시가 붙은 줄에서만, 그 진단으로 실패해야 한다.
// 노트: 09-07_반복문과_범위 §9
package core.basics.errors

// region loop-rules
fun loopRules() {
    for (x in 0.0..1.0) println(x) // ❌ 컴파일 오류(ITERATOR_MISSING)
    for (i in 1..3) {
        i = i + 1 // ❌ 컴파일 오류(VAL_REASSIGNMENT)
    }
    for (n in 5) println(n) // ❌ 컴파일 오류(ITERATOR_AMBIGUITY)
}
// endregion
