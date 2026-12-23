// 노트: 14-02_const와_최상위_프로퍼티
package core.delegation.errors

// region const-rules
const val NAMES = listOf("가") // ❌ 컴파일 오류(TYPE_CANT_BE_USED_FOR_CONST_VAL)
const val HOW_MANY = listOf("가").size // ❌ 컴파일 오류(CONST_VAL_WITH_NON_CONST_INITIALIZER)
const val NOW: Int get() = 3 // ❌ 컴파일 오류(CONST_VAL_WITH_GETTER)

class Settings {
    const val MAX = 3 // ❌ 컴파일 오류(CONST_VAL_NOT_TOP_LEVEL_OR_OBJECT)
}

val message = "고쳐 쓰세요"

@Deprecated(message) // ❌ 컴파일 오류(NON_CONST_VAL_USED_IN_CONSTANT_EXPRESSION)
fun old() {}
// endregion
