// 노트: 22-01_어노테이션_기초
package meta.annotations

import java.lang.reflect.AnnotatedElement
import kotlin.reflect.KProperty1
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.findAnnotations
import kotlin.reflect.full.primaryConstructor
import kotlin.reflect.jvm.javaField
import kotlin.reflect.jvm.javaGetter

// region declare
@Target(AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.RUNTIME)
annotation class MaxLength(val value: Int, val message: String = "너무 길어요")
// endregion

// region attach
const val NICKNAME_LIMIT = 8

class SignUp(
    @MaxLength(NICKNAME_LIMIT) val nickname: String,
    @MaxLength(40, message = "소개는 40자까지예요") val bio: String,
)

val quiet = SignUp("아주아주아주긴별명이에요", "")
// endregion

// region read
fun limitOf(property: KProperty1<SignUp, *>): Int? = property.findAnnotation<MaxLength>()?.value
// endregion

// region places
annotation class Plain

@Target(AnnotationTarget.FIELD, AnnotationTarget.VALUE_PARAMETER)
annotation class ForJava

class Places(
    @Plain val first: Int,
    @ForJava val second: Int,
    @get:Plain val third: Int,
    @all:Plain val fourth: Int,
)
// endregion

/** 어노테이션이 실제로 붙은 자리 이름을 모은다 */
fun placesOf(name: String): List<String> {
    val property = Places::class.members.filterIsInstance<KProperty1<Places, *>>().first { it.name == name }
    val parameter = Places::class.primaryConstructor!!.parameters.first { it.name == name }
    return buildList {
        if (parameter.annotations.isNotEmpty()) add("param")
        if (property.annotations.isNotEmpty()) add("property")
        if (property.javaField.hasAny()) add("field")
        if (property.javaGetter.hasAny()) add("get")
    }
}

private fun AnnotatedElement?.hasAny(): Boolean = this != null && annotations.isNotEmpty()

// region repeat
@Repeatable
annotation class Tag(val name: String)

@Tag("신메뉴")
@Tag("겨울")
class Tteokguk

fun tags(): List<String> = Tteokguk::class.findAnnotations<Tag>().map { it.name }
// endregion

// region instance
fun check(text: String, rule: MaxLength): String = if (text.length > rule.value) rule.message else "좋아요"

val answer: String = check("안녕하세요", MaxLength(3))
// endregion
