// 노트: 22-03_리플렉션_기초
package core.meta

import kotlin.reflect.KClass
import kotlin.reflect.KProperty1
import kotlin.reflect.cast
import kotlin.reflect.safeCast
import kotlin.reflect.typeOf

// region classes
open class Animal
class Cat : Animal()

val written: KClass<Animal> = Animal::class

fun actual(animal: Animal): String? = animal::class.simpleName
// endregion

// region same
fun questions(pet: Animal): List<Boolean> = listOf(
    pet is Animal,
    Animal::class.isInstance(pet),
    pet::class == Animal::class,
    pet::class == Cat::class,
)
// endregion

// region by-class
class Box {
    private val things = mutableListOf<Any>("귤", 3, "빵", Cat())

    fun <T : Any> pick(type: KClass<T>): List<T> = things.mapNotNull { type.safeCast(it) }
}
// endregion

// region cast
fun castResult(value: Any, type: KClass<*>): String =
    if (type.isInstance(value)) "맞아요: ${type.cast(value)}" else "아니에요"
// endregion

// region properties
data class Book(val title: String, val price: Int)

fun <T, V> column(items: List<T>, property: KProperty1<T, V>): String =
    items.joinToString(prefix = "${property.name}: ") { property.get(it).toString() }
// endregion

// region types
fun typesDiffer(): Boolean = typeOf<List<String>>() != typeOf<List<String?>>()
// endregion
