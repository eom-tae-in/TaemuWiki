// 노트: 40-05_자바에서_코틀린_호출하기
package interop.books

import java.io.IOException

// region book
class Book(val title: String, var stock: Int, val isNew: Boolean) {
    companion object {
        const val MAX_LOANS = 5
        fun plain(title: String): Book = Book(title, 1, false)

        @JvmStatic
        fun of(title: String): Book = Book(title, 1, true)

        @JvmField
        val EMPTY: Book = Book("", 0, false)
    }
}
// endregion

// region throws
fun loadQuietly(path: String): String = throw IOException(path)

@Throws(IOException::class)
fun load(path: String): String = throw IOException(path)
// endregion

// region default-method
interface Greeter {
    val name: String
    fun greet(): String = "안녕, $name"
}
// endregion

// region value-class
@JvmInline
value class Isbn(val digits: String)

fun shelfOf(isbn: Isbn): String = isbn.digits.takeLast(1)

@JvmName("shelfOfIsbn")
fun shelfFor(isbn: Isbn): String = isbn.digits.takeLast(1)
// endregion

// region record
@JvmRecord
data class Loan(val title: String, val days: Int)
// endregion
