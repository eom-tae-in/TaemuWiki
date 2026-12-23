// 노트: 15-08_변성_규칙과_JVM_시그니처(심화)
package interop.compiled

// region shelf
open class Item
class Pen : Item()

interface Source<out T> { fun next(): T }
interface Sink<in T> { fun put(value: T) }
// endregion

// region signatures
fun readAll(items: List<Item>): Int = items.size
fun readPens(pens: List<Pen>): Int = pens.size
fun makeAll(): List<Item> = listOf(Item())
fun changeAll(items: MutableList<Item>) { items += Item() }
fun pour(sink: Sink<Pen>) = sink.put(Pen())
// endregion

// region annotations
fun plain(items: List<@JvmSuppressWildcards Item>): Int = items.size
fun loose(pens: List<@JvmWildcard Pen>): Int = pens.size
// endregion

// region bridge
class PenSource : Source<Pen> { override fun next(): Pen = Pen() }
class Version(val number: Int) : Comparable<Version> {
    override fun compareTo(other: Version): Int = number.compareTo(other.number)
}
// endregion
