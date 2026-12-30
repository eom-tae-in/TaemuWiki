// 노트: 18-13_컬렉션_인터페이스의_JVM_매핑(심화)
package interop.compiled

// region signatures
fun readOnly(books: List<String>): Int = books.size
fun growing(books: MutableList<String>) { books.add("새 책") }
// endregion

// region checks
fun canChange(value: Any): Boolean = value is MutableList<*>
fun canRead(value: Any): Boolean = value is List<*>
// endregion

// region own-list
class Pair2(private val left: String, private val right: String) : AbstractList<String>() {
    override val size: Int get() = 2
    override fun get(index: Int): String = if (index == 0) left else right
}
// endregion

// region own-interface
class OneBook(private val title: String) : Collection<String> {
    override val size: Int get() = 1
    override fun isEmpty(): Boolean = false
    override fun contains(element: String): Boolean = element == title
    override fun containsAll(elements: Collection<String>): Boolean = elements.all { it in this }
    override fun iterator(): Iterator<String> = listOf(title).iterator()
}
// endregion

// region shelf
class Shelf {
    private val titles = mutableListOf("코틀린")
    fun view(): List<String> = titles
    fun copy(): List<String> = titles.toList()
}
// endregion
