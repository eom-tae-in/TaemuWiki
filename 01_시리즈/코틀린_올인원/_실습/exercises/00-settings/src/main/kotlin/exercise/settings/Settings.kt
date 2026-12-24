// 체크포인트: 타입 안전 설정 DSL (노트 00-06_코틀린_핵심_심화_경로, 안내 실습_00_타입_안전_설정_DSL)
package exercise.settings

import kotlin.properties.ReadOnlyProperty
import kotlin.reflect.KProperty

/** 지켜야 할 조건 하나 */
class Rule<in T>(val message: String, val holds: (T) -> Boolean)

/** 설정 하나를 가리키는 열쇠. 어떤 타입의 값이 들어 있는지 안다 */
class Key<T : Any>(
    val name: String,
    val default: T?,
    val rules: List<Rule<T>>,
    val read: (String) -> T?,
)

/** val port by int()의 int()가 돌려주는 것. 프로퍼티의 이름을 받아 열쇠를 만든다 */
class KeyMaker<T : Any>(
    private val default: T?,
    private val rules: List<Rule<T>> = emptyList(),
    private val read: (String) -> T?,
) {
    fun rule(message: String, holds: (T) -> Boolean): KeyMaker<T> =
        KeyMaker(default, rules + Rule(message, holds), read)

    /** 1. 이름이 "접두사.프로퍼티이름"인 열쇠를 하나 만들어 schema에 적고, 읽을 때마다 그 열쇠를 돌려준다 */
    operator fun provideDelegate(schema: Schema, property: KProperty<*>): ReadOnlyProperty<Schema, Key<T>> =
        TODO("1단계")
}

/** 함께 쓰는 열쇠의 묶음 */
abstract class Schema(val prefix: String) {
    /** 1. 선언한 차례대로 모든 열쇠 */
    val keys: List<Key<*>> get() = TODO("1단계")

    fun <T : Any> key(default: T? = null, read: (String) -> T?): KeyMaker<T> = KeyMaker(default, read = read)

    fun text(default: String? = null): KeyMaker<String> = key(default) { it }

    fun int(default: Int? = null): KeyMaker<Int> = key(default) { it.toIntOrNull() }

    /** 3. enum의 이름을 대소문자 가리지 않고 읽는다 */
    inline fun <reified E : Enum<E>> choice(default: E? = null): KeyMaker<E> =
        key(default) { TODO("3단계") }
}

/** 한 층에서 찾은 결과. 층에 없으면 null이다 */
sealed interface Found<out T> {
    data class Value<out T>(val value: T) : Found<T>
    data class Unreadable(val text: String) : Found<Nothing>
}

/** 값이 온 곳 하나. 코드, 파일, 환경 변수처럼 */
interface Layer {
    val names: Set<String>
    fun <T : Any> find(key: Key<T>): Found<T>?
}

/** 글자로 온 설정 */
class TextLayer(private val texts: Map<String, String>) : Layer {
    override val names: Set<String> get() = texts.keys

    /** 3. key.read로 읽는다 */
    override fun <T : Any> find(key: Key<T>): Found<T>? = TODO("3단계")
}

class LayerBuilder {
    /** 2. ServerKeys { port set 8080 } */
    operator fun <S : Schema> S.invoke(block: S.() -> Unit): Unit = TODO("2단계")

    /** 2. 값을 적어 둔다. 타입이 다른 값은 컴파일되지 않아야 한다 */
    infix fun <T : Any> Key<T>.set(value: T): Unit = TODO("2단계")

    /** 2. 완성본을 돌려준다. 6. 돌려준 뒤에는 빌더를 더 만져도 바뀌지 않는다 */
    fun build(): Layer = TODO("2단계")
}

fun layer(block: LayerBuilder.() -> Unit): Layer = LayerBuilder().apply(block).build()

/** 설정의 모든 문제를 한꺼번에 알린다 */
class SettingsException(val problems: List<String>) :
    IllegalArgumentException("설정에 문제가 ${problems.size}개 있어요\n" + problems.joinToString("\n") { "- $it" })

/** 검사를 마친 설정 */
interface Settings {
    /** 2. 열쇠의 타입으로 돌려준다. 6. 묶음에 없는 열쇠면 이름을 담은 IllegalArgumentException */
    operator fun <T : Any> get(key: Key<T>): T
}

/**
 * 2. 층에서 값을 찾고, 없으면 기본값을 쓴다.
 * 4. 여러 층에 있으면 뒤의 층이 이긴다.
 * 5. 문제를 모두 모아 SettingsException 하나로 던진다.
 */
fun settingsOf(vararg schemas: Schema, layers: List<Layer>): Settings = TODO("2단계")
