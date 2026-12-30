// 노트: 14-07_위임_프로퍼티
package core.delegation.errors

import kotlin.reflect.KProperty

// region delegated-property-rules
class Fixed {
    operator fun getValue(owner: Any?, property: KProperty<*>): Int = 7
}

class Screen {
    val width: Int by Fixed()
    var height: Int by Fixed() // ❌ 컴파일 오류(DELEGATE_SPECIAL_FUNCTION_MISSING)
    val title: String by Fixed() // ❌ 컴파일 오류(DELEGATE_SPECIAL_FUNCTION_RETURN_TYPE_MISMATCH)
    val name: String by "글자" // ❌ 컴파일 오류(DELEGATE_SPECIAL_FUNCTION_MISSING)
}
// endregion
