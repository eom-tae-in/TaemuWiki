// 노트: 22-06_메타프로그래밍_지도
package meta.map

import kotlin.reflect.KClass
import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.primaryConstructor

// region by-hand
data class Coffee(val name: String, val price: Int)

fun Coffee.toMap(): Map<String, Any?> = mapOf(
    "name" to name,
    "price" to price,
)
// endregion

// region by-reflection
fun toMapByReflection(value: Any): Map<String, Any?> =
    value::class.memberProperties.associate { it.name to it.getter.call(value) }
// endregion

// region generate
fun writeToMap(type: KClass<*>): String = buildString {
    appendLine("fun ${type.simpleName}.toMap(): Map<String, Any?> = mapOf(")
    for (parameter in type.primaryConstructor!!.parameters) {
        appendLine("    \"${parameter.name}\" to ${parameter.name},")
    }
    append(")")
}
// endregion
