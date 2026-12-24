// 노트: 실습_00_타입_안전_설정_DSL의 해설. 변성 없는 열쇠만 다른 타입의 값을 막아요.
package core.dsl

// region invariant
class Key<T : Any>(val name: String)

infix fun <T : Any> Key<T>.set(value: T) = println("$name = $value")

fun wrongType(port: Key<Int>) = port set "8080" // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
// endregion

// region covariant
class LooseKey<out T : Any>(val name: String)

infix fun <T : Any> LooseKey<T>.put(value: T) = println("$name = $value")

fun looseType(port: LooseKey<Int>) = port put "8080"
// endregion
