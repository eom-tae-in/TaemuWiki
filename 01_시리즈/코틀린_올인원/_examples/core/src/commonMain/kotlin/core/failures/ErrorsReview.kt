// 예외와 오류 모델링 복습 (노트 19-99_예외와_오류_모델링_복습)
package core.failures

// region quiz-order
fun quizOrder(log: MutableList<String>): Int {
    try {
        Faucet("찬물", log).use { faucet ->
            faucet.pour(1)
            faucet.pour(9)
            log += "여기까지 왔어요"
        }
    } catch (e: IllegalArgumentException) {
        log += "잡음"
        return log.size
    } finally {
        log += "끝"
    }
    return -1
}
// endregion

// region quiz-result
fun quizResults(): List<Any?> = listOf(
    runCatching { "7".toInt() }.map { it * 2 }.getOrNull(),
    runCatching { "칠".toInt() }.map { it * 2 }.getOrNull(),
    runCatching { "칠".toInt() }.recover { 0 }.getOrThrow(),
    runCatching { "7".toInt() }.mapCatching { require(it > 10); it }.isFailure,
)
// endregion

// region sales
data class SaleLine(val item: String, val count: Int)

sealed interface LineCheck {
    data class Good(val sale: SaleLine) : LineCheck

    data class Bad(val lineNumber: Int, val reason: String) : LineCheck
}

fun checkLine(lineNumber: Int, line: String): LineCheck {
    val cells = line.split(",").map { it.trim() }
    if (cells.size != 2) return LineCheck.Bad(lineNumber, "칸이 ${cells.size}개예요")
    val (item, countText) = cells
    val count = countText.toIntOrNull() ?: return LineCheck.Bad(lineNumber, "개수가 숫자가 아니에요: $countText")
    if (count <= 0) return LineCheck.Bad(lineNumber, "개수는 1 이상이어야 해요: $count")
    return LineCheck.Good(SaleLine(item, count))
}

data class Import(val sales: List<SaleLine>, val problems: List<LineCheck.Bad>)

fun importSales(source: () -> LineSource): Import {
    val checks = source().use { opened ->
        opened.lines().mapIndexed { index, line -> checkLine(index + 1, line) }.toList()
    }
    return Import(
        sales = checks.filterIsInstance<LineCheck.Good>().map { it.sale },
        problems = checks.filterIsInstance<LineCheck.Bad>(),
    )
}

fun report(result: Import): String = buildString {
    appendLine("${result.sales.size}줄을 읽었어요. 모두 ${result.sales.sumOf { it.count }}개")
    for (problem in result.problems) appendLine("${problem.lineNumber}번째 줄: ${problem.reason}")
}
// endregion
