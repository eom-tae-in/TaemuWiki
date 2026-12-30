// 컬렉션 변환 연산 (노트 18-04_컬렉션_변환_연산)
package core.collections

// region data
data class Book(val title: String, val author: String, val price: Int, val tags: List<String> = emptyList())

val books: List<Book> = listOf(
    Book("별 헤는 밤", "윤동주", 9_000, listOf("시", "고전")),
    Book("코틀린 첫걸음", "김코", 28_000, listOf("개발")),
    Book("서시", "윤동주", 8_000, listOf("시")),
)
// endregion

// region smallest
val titles: List<String> = books.map { it.title }
val labels: List<String> = books.mapIndexed { index, book -> "${index + 1}. ${book.title}" }
// endregion

// region flat-map
val nestedTags: List<List<String>> = books.map { it.tags }
val allTags: List<String> = books.flatMap { it.tags }
val sameTags: List<String> = nestedTags.flatten()
// endregion

// region map-not-null
val numbersOnly: List<Int> = listOf("1", "둘", "3").mapNotNull { it.toIntOrNull() }
// endregion

// region associate
val byTitle: Map<String, Book> = books.associateBy { it.title }
val titleLengths: Map<String, Int> = titles.associateWith { it.length }
val lastByAuthor: Map<String, String> = books.associate { it.author to it.title }
// endregion

// region zip
val seats: List<Pair<String, Int>> = listOf("가", "나", "다").zip(listOf(1, 2))
val gaps: List<Int> = listOf(3, 7, 8, 15).zipWithNext { left, right -> right - left }
val unzipped: Pair<List<String>, List<Int>> = seats.unzip()
// endregion

// region join
val receipt: String = books.joinToString(separator = ", ", prefix = "[", postfix = "]", limit = 2, truncated = "그 외") { it.title }
// endregion
