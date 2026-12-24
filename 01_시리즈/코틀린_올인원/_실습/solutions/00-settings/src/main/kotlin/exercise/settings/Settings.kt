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

    operator fun provideDelegate(schema: Schema, property: KProperty<*>): ReadOnlyProperty<Schema, Key<T>> {
        val key = Key("${schema.prefix}.${property.name}", default, rules, read)
        schema.register(key)
        return ReadOnlyProperty { _, _ -> key }
    }
}

/** 함께 쓰는 열쇠의 묶음 */
abstract class Schema(val prefix: String) {
    private val registered = mutableListOf<Key<*>>()

    /** 선언한 차례대로 모든 열쇠 */
    val keys: List<Key<*>> get() = registered.toList()

    internal fun register(key: Key<*>) {
        registered += key
    }

    fun <T : Any> key(default: T? = null, read: (String) -> T?): KeyMaker<T> = KeyMaker(default, read = read)

    fun text(default: String? = null): KeyMaker<String> = key(default) { it }

    fun int(default: Int? = null): KeyMaker<Int> = key(default) { it.toIntOrNull() }

    /** enum의 이름을 대소문자 가리지 않고 읽는다 */
    inline fun <reified E : Enum<E>> choice(default: E? = null): KeyMaker<E> =
        key(default) { text -> enumValues<E>().find { it.name.equals(text, ignoreCase = true) } }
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

    override fun <T : Any> find(key: Key<T>): Found<T>? {
        val text = texts[key.name] ?: return null
        val value = key.read(text) ?: return Found.Unreadable(text)
        return Found.Value(value)
    }
}

class LayerBuilder {
    private val values = TypedValues()

    operator fun <S : Schema> S.invoke(block: S.() -> Unit) = block()

    infix fun <T : Any> Key<T>.set(value: T) {
        values[this] = value
    }

    fun build(): Layer = TypedLayer(values.copy())
}

private class TypedLayer(private val values: TypedValues) : Layer {
    override val names: Set<String> get() = values.names

    override fun <T : Any> find(key: Key<T>): Found<T>? = values[key]?.let { Found.Value(it) }
}

fun layer(block: LayerBuilder.() -> Unit): Layer = LayerBuilder().apply(block).build()

/** 설정의 모든 문제를 한꺼번에 알린다 */
class SettingsException(val problems: List<String>) :
    IllegalArgumentException("설정에 문제가 ${problems.size}개 있어요\n" + problems.joinToString("\n") { "- $it" })

/** 검사를 마친 설정 */
interface Settings {
    operator fun <T : Any> get(key: Key<T>): T
}

private class CheckedSettings(private val values: TypedValues) : Settings {
    override fun <T : Any> get(key: Key<T>): T =
        requireNotNull(values[key]) { "${key.name}: settingsOf에 넘긴 묶음에 없는 열쇠예요" }
}

/** 뒤의 층이 이긴다. 문제가 있으면 모두 모아 [SettingsException] 하나로 던진다 */
fun settingsOf(vararg schemas: Schema, layers: List<Layer>): Settings {
    val values = TypedValues()
    val keys = schemas.flatMap { it.keys }
    val problems = keys.flatMap { key -> settle(key, layers, values) } + unknownNames(schemas, keys, layers)
    if (problems.isNotEmpty()) throw SettingsException(problems)
    return CheckedSettings(values)
}

/** 열쇠 하나의 값을 정해 [into]에 넣고, 그 값의 문제를 돌려준다 */
private fun <T : Any> settle(key: Key<T>, layers: List<Layer>, into: TypedValues): List<String> {
    val value = when (val found = layers.asReversed().firstNotNullOfOrNull { it.find(key) }) {
        is Found.Value -> found.value
        is Found.Unreadable -> return listOf("${key.name}: 읽을 수 없는 값이에요 (${found.text})")
        null -> key.default ?: return listOf("${key.name}: 값이 없어요")
    }
    into[key] = value
    return key.rules.filterNot { it.holds(value) }.map { "${key.name}: ${it.message} ($value)" }
}

private fun unknownNames(schemas: Array<out Schema>, keys: List<Key<*>>, layers: List<Layer>): List<String> {
    val known = keys.map { it.name }.toSet()
    return layers.flatMap { it.names }
        .distinct()
        .filter { name -> name !in known && schemas.any { name.startsWith("${it.prefix}.") } }
        .map { "$it: 모르는 이름이에요" }
}
