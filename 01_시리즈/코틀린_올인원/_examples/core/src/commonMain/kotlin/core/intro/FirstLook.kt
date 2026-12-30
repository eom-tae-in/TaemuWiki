// 07-01 한눈에 보는 코틀린 — 작은 책장 프로그램으로 코틀린의 인상을 본다
package core.intro

// region book
data class Book(val title: String, val pages: Int, val memo: String? = null)

val shelf = listOf(
    Book("어린 왕자", 136, memo = "여우 이야기"),
    Book("토지 1", 520),
    Book("코스모스", 584, memo = "천천히 읽기"),
)
// endregion

// region describe
fun lengthOf(book: Book): String = when {
    book.pages < 200 -> "짧은 책"
    book.pages < 500 -> "보통 책"
    else -> "긴 책"
}

fun describe(book: Book): String {
    val memo = book.memo ?: "메모 없음"      // memo가 null이면 오른쪽 값을 쓴다
    return "${book.title}(${lengthOf(book)}) - $memo"
}
// endregion

// region long-books
fun longBookTitles(books: List<Book>): List<String> =
    books.filter { it.pages >= 500 }        // 500쪽 이상만 고르고
        .map { it.title }                   // 제목만 뽑는다
// endregion
