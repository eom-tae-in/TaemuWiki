// 컴파일되지 않아야 하는 예제. "// ❌ 컴파일 오류(진단)" 표시가 붙은 줄에서만, 그 진단으로 실패해야 한다.
// 노트: 09-02_val과_var §5, §9
package core.basics.errors

// region val-rules
fun valRules(total: Int) {
    val fee: Int
    if (total >= 30_000) fee = 0
    println(fee) // ❌ 컴파일 오류(UNINITIALIZED_VARIABLE)

    val point = 10
    point = 20 // ❌ 컴파일 오류(VAL_REASSIGNMENT)

    var count = 0
    count = "세 개" // ❌ 컴파일 오류(ASSIGNMENT_TYPE_MISMATCH)

    val later // ❌ 컴파일 오류(VARIABLE_WITH_NO_TYPE_NO_INITIALIZER)
}
// endregion

// region const-rules
fun today(): String = "월요일"

const val TODAY = today() // ❌ 컴파일 오류(CONST_VAL_WITH_NON_CONST_INITIALIZER)
// endregion
