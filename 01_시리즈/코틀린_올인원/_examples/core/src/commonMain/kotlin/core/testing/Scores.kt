// kotlin.test로 확인할 코드 (노트 49-02_kotlin.test와_어설션)
package core.testing

// region scores
sealed interface ParsedScore {
    data class Valid(val name: String, val score: Int) : ParsedScore

    data class Invalid(val reason: String) : ParsedScore
}

fun parseScore(line: String): ParsedScore {
    val cells = line.split(":").map { it.trim() }
    if (cells.size != 2) return ParsedScore.Invalid("칸이 ${cells.size}개예요")
    val score = cells[1].toIntOrNull() ?: return ParsedScore.Invalid("숫자가 아니에요: ${cells[1]}")
    return ParsedScore.Valid(cells[0], score)
}

fun averageScore(scores: List<Int>): Double {
    require(scores.isNotEmpty()) { "점수가 없어요" }
    return scores.average()
}

fun bestName(scores: List<ParsedScore.Valid>): String? = scores.maxByOrNull { it.score }?.name
// endregion
