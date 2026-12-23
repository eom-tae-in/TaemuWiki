// 노트: 22-99_어노테이션·리플렉션·메타프로그래밍_복습
package meta.review

import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.primaryConstructor

// region use
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class Key(val name: String)

class Speaker(@Key("볼륨") val volume: Int = 5, @Key("이름") val name: String)

val livingRoom: Speaker = load("이름 = 거실")
// endregion

// region load
inline fun <reified T : Any> load(text: String): T = load(T::class, text)

fun <T : Any> load(type: KClass<T>, text: String): T {
    val written = text.lines().filter { "=" in it }
        .associate { it.substringBefore("=").trim() to it.substringAfter("=").trim() }
    val constructor = requireNotNull(type.primaryConstructor) { "${type.simpleName}에는 주 생성자가 없어요" }
    val arguments = constructor.parameters.mapNotNull { parameter ->
        val key = parameter.findAnnotation<Key>()?.name ?: parameter.name
        written[key]?.let { parameter to convert(it, parameter.type) }
    }.toMap()
    return constructor.callBy(arguments)
}
// endregion

// region convert
private fun convert(text: String, type: KType): Any = when (type.classifier) {
    String::class -> text
    Int::class -> text.toInt()
    Boolean::class -> text.toBooleanStrict()
    else -> throw IllegalArgumentException("$type 타입은 아직 못 읽어요")
}
// endregion
