// 콘솔 가계부의 화면. 이 파일은 고치지 않아도 돼요.
package exercise.ledger

fun main() {
    val ledger = Ledger()
    println("한 줄씩 적어요. 예: 2026-12-03 | 지출 | 8,500 | 식비")
    println("'목록 2026-12', '보고서 2026-12', '끝'도 쓸 수 있어요.")
    while (true) {
        val input = readlnOrNull()?.trim() ?: return
        when {
            input == "끝" -> return
            input.startsWith("목록 ") -> ledger.lines(monthOf(input)).forEach(::println)
            input.startsWith("보고서 ") -> println(ledger.report(monthOf(input)))
            else -> println(answerTo(ledger.add(input)))
        }
    }
}

private fun monthOf(command: String): String = command.substringAfter(" ").trim()

private fun answerTo(result: AddResult): String = when (result) {
    AddResult.Added -> "적었어요"
    is AddResult.Rejected -> "못 적었어요. ${result.reason}"
}
