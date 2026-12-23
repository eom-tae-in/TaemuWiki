// 코틀린의 함수형 프로그래밍 (노트 20-02_코틀린의_함수형_프로그래밍)
package core.paradigms

// region impure
class TicketMachine {
    private var last = 0

    fun next(): String = "대기 ${++last}번"
}
// endregion

// region pure
fun ticketAfter(last: Int): String = "대기 ${last + 1}번"
// endregion

// region expression
enum class Mood { GOOD, SOSO, BAD }

fun moodOf(score: Int): Mood = when {
    score >= 80 -> Mood.GOOD
    score >= 50 -> Mood.SOSO
    else -> Mood.BAD
}

fun comment(score: Int): String {
    val mood = moodOf(score)
    val word = if (mood == Mood.GOOD) "좋아요" else "힘내요"
    return "$score 점, $word"
}
// endregion

// region compose
infix fun <A, B, C> ((A) -> B).then(next: (B) -> C): (A) -> C = { input -> next(this(input)) }

val tidy: (String) -> String = String::trim
val shorten: (String) -> String = { it.take(5) }
val toTag: (String) -> String = { "#$it" }

val makeTag: (String) -> String = tidy then shorten then toTag
// endregion

// region fold-state
data class Walk(val x: Int = 0, val y: Int = 0)

fun step(at: Walk, command: Char): Walk = when (command) {
    '위' -> at.copy(y = at.y + 1)
    '아' -> at.copy(y = at.y - 1)
    '왼' -> at.copy(x = at.x - 1)
    '오' -> at.copy(x = at.x + 1)
    else -> at
}

fun follow(commands: String): Walk = commands.fold(Walk(), ::step)

fun trail(commands: String): List<Walk> = commands.runningFold(Walk(), ::step)
// endregion

// region core-and-shell
data class Member(val name: String, val lastVisitDay: Int)

data class Letter(val to: String, val text: String)

fun lettersFor(members: List<Member>, today: Int): List<Letter> = members
    .filter { today - it.lastVisitDay >= 30 }
    .map { Letter(it.name, "${it.name} 님, ${today - it.lastVisitDay}일 만이에요") }

class LetterJob(
    private val loadMembers: () -> List<Member>,
    private val today: () -> Int,
    private val send: (Letter) -> Unit,
) {
    fun run(): Int {
        val letters = lettersFor(loadMembers(), today())
        letters.forEach(send)
        return letters.size
    }
}
// endregion

// region hidden-effect
fun numberLines(lines: List<String>): List<String> {
    var number = 0
    return lines.map { "${++number}. $it" }
}

fun numberLinesPurely(lines: List<String>): List<String> =
    lines.mapIndexed { index, line -> "${index + 1}. $line" }
// endregion
