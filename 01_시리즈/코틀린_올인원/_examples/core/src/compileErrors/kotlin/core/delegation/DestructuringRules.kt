// 노트: 14-05_구조_분해_선언
package core.delegation.errors

// region destructuring-rules
data class Point(val x: Int, val y: Int)
class Plain(val x: Int)

fun destructuringRules(point: Point, plain: Plain) {
    val (a, b, c) = point // ❌ 컴파일 오류(COMPONENT_FUNCTION_MISSING)
    val (d) = plain // ❌ 컴파일 오류(COMPONENT_FUNCTION_MISSING)
    val [e, f] = point // ❌ 컴파일 오류(UNSUPPORTED_FEATURE)
}
// endregion
