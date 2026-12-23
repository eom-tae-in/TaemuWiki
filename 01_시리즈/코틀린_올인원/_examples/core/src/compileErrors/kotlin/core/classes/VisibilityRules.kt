// 노트: 13-03_가시성_변경자와_모듈
package core.classes.errors

// region visibility-rules
open class Safe(private val secret: String) {
    protected val hint: String = secret.take(1)
}

private class Hidden

fun visibilityRules(safe: Safe) {
    safe.secret // ❌ 컴파일 오류(INVISIBLE_REFERENCE)
    safe.hint // ❌ 컴파일 오류(INVISIBLE_REFERENCE)
}

fun leak(): Hidden = Hidden() // ❌ 컴파일 오류(EXPOSED_FUNCTION_RETURN_TYPE)
// endregion
