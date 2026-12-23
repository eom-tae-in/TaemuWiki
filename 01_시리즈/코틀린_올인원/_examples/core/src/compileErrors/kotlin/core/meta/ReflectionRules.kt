// 노트: 22-03_리플렉션_기초
package core.meta.errors

import kotlin.reflect.KClass

// region class-literal
fun nameOf(value: String?) = value::class // ❌ 컴파일 오류(EXPRESSION_OF_NULLABLE_TYPE_IN_CLASS_LITERAL_LHS)

val texts = List<String>::class // ❌ 컴파일 오류(CLASS_LITERAL_LHS_NOT_A_CLASS)

fun <T : Any> kind(): KClass<T> = T::class // ❌ 컴파일 오류(TYPE_PARAMETER_AS_REIFIED)
// endregion
