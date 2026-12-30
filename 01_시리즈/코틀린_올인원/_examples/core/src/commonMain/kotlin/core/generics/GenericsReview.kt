// 노트: 15-99_제네릭_복습
package core.generics

// region quiz-variance
fun quizVariance(): List<Int> {
    val cats: List<Cat> = listOf(Cat("나비"))
    val animals: List<Animal> = cats
    val more: List<Animal> = animals + Dog("바둑이")
    return listOf(cats.size, animals.size, more.size)
}
// endregion

// region quiz-erasure
inline fun <reified T> fits(value: Any?): Boolean = value is T

fun quizErasure(): List<Boolean> = listOf(
    fits<String>("가"),
    fits<List<Int>>(listOf("가")),
    fits<String?>(null),
    fits<Set<Int>>(listOf(1)),
)
// endregion

// region settings
class Key<T : Any>(val name: String, val default: T)

class Settings {
    private val values = mutableMapOf<Key<*>, Any>()

    operator fun <T : Any> set(key: Key<T>, value: T) {
        values[key] = value
    }

    @Suppress("UNCHECKED_CAST")
    operator fun <T : Any> get(key: Key<T>): T = (values[key] ?: key.default) as T

    fun names(): List<String> = values.keys.map { it.name }
}

object Keys {
    val fontSize: Key<Int> = Key("fontSize", 14)
    val theme: Key<String> = Key("theme", "밝게")
    val recent: Key<List<String>> = Key("recent", emptyList())
}

fun settingsExample(): List<Any> {
    val settings = Settings()
    settings[Keys.fontSize] = settings[Keys.fontSize] + 2
    settings[Keys.recent] = settings[Keys.recent] + "코틀린"
    return listOf(settings[Keys.fontSize], settings[Keys.theme].length, settings[Keys.recent], settings.names())
}
// endregion
