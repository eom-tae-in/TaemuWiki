// 체크포인트 정답: 거래를 기억하는 객체 (안내 실습_00_콘솔_가계부, 해설 해설_00_콘솔_가계부)
package exercise.ledger

sealed interface AddResult {
    data object Added : AddResult

    data class Rejected(val reason: String) : AddResult
}

class Ledger {
    private val transactions = mutableListOf<Transaction>()

    fun add(line: String): AddResult = when (val parsed = parseLine(line)) {
        is ParsedLine.Valid -> {
            transactions += parsed.transaction
            AddResult.Added
        }
        is ParsedLine.Invalid -> AddResult.Rejected(explain(parsed.problem))
    }

    fun lines(month: String): List<String> = inMonth(month).sortedBy { it.date }.map(::describe)

    fun income(month: String): Long = incomeOf(inMonth(month))

    fun expense(month: String): Long = expenseOf(inMonth(month))

    fun expenseByCategory(month: String): List<Pair<String, Long>> = categoriesOf(inMonth(month))

    fun topCategory(month: String): String? = expenseByCategory(month).firstOrNull()?.first

    fun report(month: String): String = reportOf(month, inMonth(month))

    private fun inMonth(month: String): List<Transaction> = transactions.filter { it.isIn(month) }
}
