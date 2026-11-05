// 컴파일되지 않아야 하는 예제. "// ❌ 컴파일 오류(진단)" 표시가 붙은 줄에서만, 그 진단으로 실패해야 한다.
// 노트: 03-01_식과_문 §9
package core.foundations.errors

// region assignment-as-expression
fun assignmentAsValue(): Int {
    var x = 0
    val y = (x = 5) // ❌ 컴파일 오류(ASSIGNMENT_IN_EXPRESSION_CONTEXT)
    return y
}
// endregion
