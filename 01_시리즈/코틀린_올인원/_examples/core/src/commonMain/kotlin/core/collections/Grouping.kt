// 그룹화와 집계 (노트 18-06_그룹화와_집계)
package core.collections

// region group-by
val byAuthor: Map<String, List<Book>> = books.groupBy { it.author }
val titlesByAuthor: Map<String, List<String>> = books.groupBy({ it.author }, { it.title })
// endregion

// region grouping-by
val countByAuthor: Map<String, Int> = books.groupingBy { it.author }.eachCount()
val spentByAuthor: Map<String, Int> = books.groupingBy { it.author }.fold(0) { sum, book -> sum + book.price }
// endregion

// region aggregate
val totalPrice: Int = books.sumOf { it.price }
val dearest: Book? = books.maxByOrNull { it.price }
val highestPrice: Int? = books.maxOfOrNull { it.price }
val noAverage: Double = emptyList<Int>().average()
// endregion

// region fold-reduce
fun foldSteps(numbers: List<Int>): List<Int> = numbers.runningFold(0) { sum, number -> sum + number * 2 }

val folded: Int = listOf(1, 2, 3).fold(0) { sum, number -> sum + number * 2 }
val reduced: Int = listOf(1, 2, 3).reduce { sum, number -> sum + number * 2 }
// endregion

// region fold-other-type
data class Balance(val income: Int = 0, val expense: Int = 0)

fun balance(entries: List<Int>): Balance = entries.fold(Balance()) { sum, entry ->
    if (entry >= 0) sum.copy(income = sum.income + entry) else sum.copy(expense = sum.expense - entry)
}
// endregion

// region chunked-windowed
val pages: List<List<Int>> = (1..7).chunked(3)
val movingAverages: List<Double> = listOf(10, 20, 60, 40).windowed(size = 3) { it.average() }
val lastWindow: List<List<Int>> = (1..5).windowed(size = 3, step = 2, partialWindows = true)
// endregion
