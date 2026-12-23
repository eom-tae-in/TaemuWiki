// 노트: 22-01_어노테이션_기초
package core.meta.errors

@Target(AnnotationTarget.FUNCTION)
annotation class Slow(val seconds: Int)

// region constant
val measured = 3

@Slow(measured) // ❌ 컴파일 오류(NON_CONST_VAL_USED_IN_CONSTANT_EXPRESSION)
fun loadAll() {}
// endregion

// region target
@Slow(3) // ❌ 컴파일 오류(WRONG_ANNOTATION_TARGET)
class Loader
// endregion

// region parameter-types
annotation class Bad(
    val name: String?, // ❌ 컴파일 오류(NULLABLE_TYPE_OF_ANNOTATION_MEMBER)
    val items: List<String>, // ❌ 컴파일 오류(INVALID_TYPE_OF_ANNOTATION_MEMBER)
)
// endregion
