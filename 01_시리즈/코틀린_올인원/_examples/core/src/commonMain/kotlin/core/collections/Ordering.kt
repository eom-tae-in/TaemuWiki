// 정렬과 원소 조회 (노트 18-07_정렬과_원소_조회)
package core.collections

// region smallest
val byPrice: List<String> = books.sortedBy { it.price }.map { it.title }
val byPriceDown: List<String> = books.sortedByDescending { it.price }.map { it.title }
// endregion

// region compare-by
val authorThenPrice: Comparator<Book> = compareBy<Book> { it.author }.thenByDescending { it.price }

val ordered: List<String> = books.sortedWith(authorThenPrice).map { it.title }
// endregion

// region stable
fun stableSort(): List<String> = listOf("나2", "가1", "나1", "가2").sortedBy { it.first() }
// endregion

// region nulls-last
val scoresDown: List<Int?> = listOf(70, null, 90).sortedWith(nullsLast(reverseOrder()))
// endregion

// region in-place-or-copy
fun inPlaceOrCopy(): String {
    val numbers = mutableListOf(3, 1, 2)
    val copy = numbers.sorted()
    val before = "$numbers"
    numbers.sort()
    return "$copy $before $numbers"
}
// endregion

// region reversed-view
fun reversedView(): Pair<List<Int>, List<Int>> {
    val numbers = mutableListOf(1, 2)
    val copy = numbers.reversed()
    val view = numbers.asReversed()
    numbers += 3
    return copy to view
}
// endregion

// region retrieve
val firstPoem: Book? = books.firstOrNull { "시" in it.tags }
val fourth: Book? = books.getOrNull(3)
val fallback: String = titles.getOrElse(9) { index -> "${index}번은 없음" }
val onlyCode: Book? = books.singleOrNull { "개발" in it.tags }
val severalPoems: Book? = books.singleOrNull { "시" in it.tags }
// endregion

// region parts
fun parts(numbers: List<Int>): List<List<Int>> = listOf(
    numbers.take(2),
    numbers.drop(2),
    numbers.takeLast(2),
    numbers.takeWhile { it < 4 },
    numbers.dropWhile { it < 4 },
    numbers.slice(1..3),
)
// endregion

// region binary-search
fun findPlace(sorted: List<Int>, value: Int): String {
    val index = sorted.binarySearch(value)
    return if (index >= 0) "${index}번에 있음" else "${-index - 1}번에 넣으면 됨"
}
// endregion
