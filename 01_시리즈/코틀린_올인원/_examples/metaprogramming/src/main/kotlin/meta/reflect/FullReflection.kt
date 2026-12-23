// 노트: 22-04_kotlin-reflect와_전체_리플렉션
package meta.reflect

import kotlin.reflect.KClass
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.primaryConstructor
import kotlin.reflect.jvm.isAccessible

// region order
data class Order(val menu: String, val count: Int = 1, val memo: String? = null)
// endregion

// region describe
fun describe(type: KClass<*>): List<String> =
    type.primaryConstructor!!.parameters.map { parameter ->
        val optional = if (parameter.isOptional) " (안 줘도 돼요)" else ""
        "${parameter.name}: ${parameter.type}$optional"
    }
// endregion

// region from-map
fun <T : Any> fromMap(type: KClass<T>, values: Map<String, Any?>): T {
    val constructor = requireNotNull(type.primaryConstructor) { "${type.simpleName}에는 주 생성자가 없어요" }
    val arguments = constructor.parameters.filter { it.name in values }.associateWith { values[it.name] }
    val missing = constructor.parameters.filter { it !in arguments && !it.isOptional }.map { it.name }
    require(missing.isEmpty()) { "${type.simpleName}을 만들려면 $missing 값이 필요해요" }
    return constructor.callBy(arguments)
}
// endregion

// region validate
@Target(AnnotationTarget.PROPERTY)
annotation class MaxLength(val value: Int)

class SignUp(@MaxLength(8) val nickname: String, @MaxLength(40) val bio: String)

fun problems(input: Any): List<String> = input::class.memberProperties.mapNotNull { property ->
    val limit = property.findAnnotation<MaxLength>() ?: return@mapNotNull null
    val text = property.getter.call(input) as String
    if (text.length > limit.value) "${property.name}은 ${limit.value}자까지예요. 지금은 ${text.length}자예요" else null
}
// endregion

// region private
class Safe(private val code: String)

fun peek(safe: Safe): Any? {
    val property = Safe::class.memberProperties.first { it.name == "code" }
    property.isAccessible = true
    return property.get(safe)
}
// endregion
