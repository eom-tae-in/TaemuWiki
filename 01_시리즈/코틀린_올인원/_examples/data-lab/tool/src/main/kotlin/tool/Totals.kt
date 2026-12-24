// 노트: 61-04_명령줄_도구_만들기. 명령줄을 모르는 계산
package tool

// region totals
class Report(val totals: Map<String, Int>, val problems: List<String>)

/** `라떼 4500`처럼 적힌 줄을 메뉴마다 더한다. 못 읽은 줄은 따로 모은다 */
fun report(lines: Sequence<String>): Report {
    val totals = sortedMapOf<String, Int>()
    val problems = mutableListOf<String>()
    lines.forEachIndexed { index, line ->
        val words = line.split(" ")
        val amount = words.getOrNull(1)?.toIntOrNull()
        when {
            line.isBlank() -> Unit
            amount == null -> 
                problems += "${index + 1}번째 줄을 못 읽었어요: $line"
            else -> totals.merge(words[0], amount, Int::plus)
        }
    }
    return Report(totals, problems)
}
// endregion
