// 노트: 15-05_타입_소거
package core.generics

// region same-class
fun sameClass(): Boolean {
    val numbers: Any = mutableListOf(1, 2)
    val words: Any = mutableListOf("가", "나")
    return numbers::class == words::class
}
// endregion

// region star-check
fun kindOf(value: Any): String = when (value) {
    is List<*> -> "목록 ${value.size}개"
    is Map<*, *> -> "맵 ${value.size}개"
    else -> "그 밖"
}
// endregion

// region known-argument
fun reserve(names: Collection<String>): String =
    if (names is List<String>) "순서 있음: ${names.first().length}" else "순서 없음"
// endregion

// region pollution
fun pollutedWords(): List<String> {
    val numbers: MutableList<Int> = mutableListOf(1)
    @Suppress("UNCHECKED_CAST")
    val words = numbers as MutableList<String>
    words += "둘"
    return words
}

fun readFirst(words: List<String>): Int {
    val first: String = words[0]
    return first.length
}
// endregion

// region check-elements
fun toWords(value: Any?): List<String>? {
    if (value !is List<*>) return null
    val words = value.filterIsInstance<String>()
    return words.takeIf { it.size == value.size }
}
// endregion

// region carry-the-type
class TypedBox<T : Any>(private val accepts: (Any) -> Boolean) {
    private val items = mutableListOf<Any>()

    fun offer(item: Any): Boolean = accepts(item) && items.add(item)

    val size: Int get() = items.size
}

fun typedBoxExample(): Pair<List<Boolean>, Int> {
    val words = TypedBox<String> { it is String }
    return listOf(words.offer("가"), words.offer(1)) to words.size
}
// endregion
