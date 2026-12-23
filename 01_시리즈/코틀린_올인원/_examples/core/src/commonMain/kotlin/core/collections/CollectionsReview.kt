// 컬렉션과 데이터 처리 복습 (노트 18-99_컬렉션과_데이터_처리_복습)
@file:Suppress("RETURN_VALUE_NOT_USED") // 결과를 버리는 모습을 일부러 보여 주는 예제

package core.collections

// region quiz-order
fun quizOrder(): List<String> {
    val log = mutableListOf<String>()
    listOf(1, 2, 3).asSequence()
        .filter { log += "고르기 $it"; it != 2 }
        .map { log += "바꾸기 $it"; it }
        .first { it > 1 }
    return log
}
// endregion

// region quiz-view
fun quizView(): List<Int> {
    val source = mutableListOf(1, 2, 3)
    val view: List<Int> = source
    val copy = source.toList()
    val lazy = source.asSequence().filter { it > 1 }
    source += 4
    return listOf(view.size, copy.size, lazy.count())
}
// endregion

// region sales
data class Sale(val item: String, val count: Int, val price: Int)

fun readSales(text: String): List<Sale> = text.lineSequence()
    .map { it.trim() }
    .filter { it.isNotEmpty() && !it.startsWith("#") }
    .mapNotNull(::readSale)
    .toList()

private fun readSale(line: String): Sale? {
    val cells = line.split(",").map { it.trim() }
    if (cells.size != 3) return null
    val (item, count, price) = cells
    return Sale(item, count.toIntOrNull() ?: return null, price.toIntOrNull() ?: return null)
}

fun report(sales: List<Sale>): String {
    val income = sales.groupingBy { it.item }.fold(0) { sum, sale -> sum + sale.count * sale.price }
    val ranking = income.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
    return buildString {
        ranking.forEachIndexed { index, (item, amount) -> appendLine("${index + 1}. $item $amount") }
        append("합계 ${income.values.sum()}")
    }
}
// endregion
