// 노트: 15-07_제네릭_API_설계
package core.generics

// region split-roles
interface Reader<out T> {
    fun find(id: Int): T?
}

interface Writer<in T> {
    fun save(id: Int, item: T)
}

class MemoryRepository<T> : Reader<T>, Writer<T> {
    private val items = mutableMapOf<Int, T>()

    override fun find(id: Int): T? = items[id]

    override fun save(id: Int, item: T) {
        items[id] = item
    }
}

fun nameTag(reader: Reader<Animal>, id: Int): String = reader.find(id)?.name ?: "빈자리"

fun saveCat(writer: Writer<Cat>) = writer.save(1, Cat("나비"))

fun splitRolesExample(): List<String> {
    val cats = MemoryRepository<Cat>()
    val animals = MemoryRepository<Animal>()
    saveCat(cats)
    saveCat(animals)
    return listOf(nameTag(cats, 1), nameTag(animals, 1), nameTag(cats, 2))
}
// endregion

// region unused-parameter
fun <T> countBefore(items: List<T>): Int = items.size

fun countAfter(items: List<*>): Int = items.size
// endregion

// region lost-type
fun cheaperLost(first: Priced, second: Priced): Priced = if (first.price <= second.price) first else second

fun <T : Priced> cheaper(first: T, second: T): T = if (first.price <= second.price) first else second

val cheaperName: String = cheaper(Coffee("라테", 4_500), Coffee("모카", 5_500)).name
// endregion

// region pretend-safe
class RawStore(private val values: Map<String, Any?>) {
    @Suppress("UNCHECKED_CAST")
    fun <T> getUnsafe(key: String): T = values[key] as T

    inline fun <reified T : Any> get(key: String): T? = raw(key) as? T

    fun raw(key: String): Any? = values[key]
}
// endregion
