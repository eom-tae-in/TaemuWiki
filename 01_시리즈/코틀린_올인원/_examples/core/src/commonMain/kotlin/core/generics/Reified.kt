// 노트: 15-06_reified_타입_매개변수
package core.generics

import kotlin.reflect.KClass
import kotlin.reflect.typeOf

// region pass-the-class
fun <T : Any> firstOf(items: List<Any>, type: KClass<T>): Any? = items.firstOrNull { type.isInstance(it) }
// endregion

// region smallest
inline fun <reified T> firstOf(items: List<Any>): T? {
    for (item in items) {
        if (item is T) return item
    }
    return null
}

fun firstOfExamples(): List<Any?> {
    val mixed = listOf(1, "가", 2.5, "나")
    val word: String? = firstOf<String>(mixed)
    val number: Int? = firstOf(mixed)
    return listOf(word, number, firstOf<Boolean>(mixed))
}
// endregion

// region expanded
fun firstWordExpanded(items: List<Any>): String? {
    for (item in items) {
        if (item is String) return item
    }
    return null
}
// endregion

// region name-and-type
inline fun <reified T> nameOf(): String = T::class.simpleName ?: "이름 없음"

inline fun <reified T> fullTypeOf(): String = typeOf<T>().toString()
// endregion

// region nested-is-erased
fun nestedExample(): Int {
    val lists: List<Any> = listOf(listOf(1, 2), "글자")
    val found = firstOf<List<String>>(lists)
    return found?.size ?: 0
}
// endregion

// region standard
fun standardExamples(): List<Any> {
    val mixed: List<Any> = listOf(1, "가", 2, "나")
    val words: List<String> = mixed.filterIsInstance<String>()
    val array: Array<String> = words.toTypedArray()
    return listOf(words, array.size)
}
// endregion

// region pass-along
inline fun <reified T> countOf(items: List<Any>): Int = items.filterIsInstance<T>().size
// endregion

// region thin-wrapper
class Registry {
    private val makers = mutableMapOf<KClass<*>, () -> Any>()

    fun <T : Any> register(type: KClass<T>, maker: () -> T) {
        makers[type] = maker
    }

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> create(type: KClass<T>): T? = makers[type]?.invoke() as T?
}

inline fun <reified T : Any> Registry.register(noinline maker: () -> T): Unit = register(T::class, maker)

inline fun <reified T : Any> Registry.create(): T? = create(T::class)

fun registryExample(): List<String?> {
    val registry = Registry()
    registry.register { Cat("나비") }
    return listOf(registry.create<Cat>()?.name, registry.create<Dog>()?.name)
}
// endregion
