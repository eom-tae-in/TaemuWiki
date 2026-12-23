// 체크포인트 정답: 합계와 보고서. 모두 받은 값만 보는 순수 함수예요.
package exercise.ledger

fun Transaction.isIn(month: String): Boolean = date.startsWith("$month-")

fun incomeOf(transactions: List<Transaction>): Long =
    transactions.filterIsInstance<Transaction.Income>().sumOf { it.amount.toLong() }

fun expenseOf(transactions: List<Transaction>): Long =
    transactions.filterIsInstance<Transaction.Expense>().sumOf { it.amount.toLong() }

fun categoriesOf(transactions: List<Transaction>): List<Pair<String, Long>> = transactions
    .filterIsInstance<Transaction.Expense>()
    .groupBy { it.category }
    .map { (category, expenses) -> category to expenseOf(expenses) }
    .sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first })

fun formatWon(amount: Long): String {
    val digits = amount.toString().removePrefix("-").reversed().chunked(3).joinToString(",").reversed()
    return if (amount < 0) "-${digits}원" else "${digits}원"
}

fun describe(transaction: Transaction): String {
    val won = formatWon(transaction.amount.toLong())
    val day = transaction.date.drop(5)
    return when (transaction) {
        is Transaction.Income -> "$day 수입 ${transaction.source} $won"
        is Transaction.Expense -> "$day 지출 ${transaction.category} $won"
        is Transaction.Transfer -> "$day 이체 ${transaction.from} > ${transaction.to} $won"
    }
}

fun reportOf(month: String, transactions: List<Transaction>): String {
    if (transactions.isEmpty()) return "${month}에는 적은 것이 없어요"
    val income = incomeOf(transactions)
    val expense = expenseOf(transactions)
    val categories = categoriesOf(transactions)
    return buildList {
        add("$month 가계부")
        add("수입 ${formatWon(income)}")
        add("지출 ${formatWon(expense)}")
        add("남은 돈 ${formatWon(income - expense)}")
        if (categories.isNotEmpty()) add("많이 쓴 곳")
        categories.forEach { (category, total) -> add("- $category ${formatWon(total)}") }
    }.joinToString("\n")
}
