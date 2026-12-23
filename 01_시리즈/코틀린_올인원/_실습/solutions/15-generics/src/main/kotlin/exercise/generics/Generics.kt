// 정답: 제네릭 (해설 해설_15_제네릭)
package exercise.generics

class Stack<T : Any> {
    private val items = mutableListOf<T>()

    val size: Int get() = items.size

    fun push(item: T) {
        items += item
    }

    fun pop(): T? = items.removeLastOrNull()

    fun peek(): T? = items.lastOrNull()
}

fun <T : Comparable<T>> bounds(items: Iterable<T>): Pair<T, T>? {
    val iterator = items.iterator()
    if (!iterator.hasNext()) return null
    var smallest = iterator.next()
    var largest = smallest
    for (item in iterator) {
        if (item < smallest) smallest = item
        if (item > largest) largest = item
    }
    return smallest to largest
}

open class Post(val title: String)
class Notice(title: String) : Post(title)

interface Feed<out T> {
    fun next(): T
}

fun firstTitle(feed: Feed<Post>): String = feed.next().title

fun noticeTitle(feed: Feed<Notice>): String = firstTitle(feed)

fun <T> moveAll(from: MutableList<out T>, to: MutableList<in T>) {
    to.addAll(from)
    from.clear()
}

fun archive(notices: MutableList<Notice>, posts: MutableList<Post>): Unit = moveAll(notices, posts)

fun asIntList(value: Any?): List<Int>? {
    if (value !is List<*>) return null
    val numbers = value.filterIsInstance<Int>()
    return numbers.takeIf { it.size == value.size }
}

inline fun <reified T> List<Any?>.splitByType(): Pair<List<T>, List<Any?>> =
    filterIsInstance<T>() to filterNot { it is T }

class Attribute<T : Any>(val name: String)

class Attributes {
    private val values = mutableMapOf<Attribute<*>, Any>()

    operator fun <T : Any> set(attribute: Attribute<T>, value: T) {
        values[attribute] = value
    }

    @Suppress("UNCHECKED_CAST")
    operator fun <T : Any> get(attribute: Attribute<T>): T? = values[attribute] as T?

    fun <T : Any> update(attribute: Attribute<T>, change: (T) -> T) {
        val current = this[attribute] ?: return
        this[attribute] = change(current)
    }
}
