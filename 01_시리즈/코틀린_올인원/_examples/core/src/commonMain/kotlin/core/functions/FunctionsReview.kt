// 노트: 12-99_함수와_람다_복습
package core.functions

// region quiz-calls
fun label(text: String, prefix: String = "[", suffix: String = "]"): String = prefix + text + suffix

fun quizCalls(): List<String> = listOf(
    label("가"),
    label("가", "<"),
    label("가", suffix = "!"),
    listOf("가", "나").joinToString("", transform = { label(it) }),
)
// endregion

// region quiz-when
fun quizWhen(): List<String> {
    val log = mutableListOf<String>()
    fun keep(action: () -> Unit): () -> Unit {
        log += "받음"
        return action
    }

    val later = keep { log += "실행" }
    log += "사이"
    later()
    later()
    return log
}
// endregion

// region quiz-types
val a: (Int) -> String = { "수 $it" }
val b: (String) -> Int = String::length
val c: (Int) -> Int = { n -> b(a(n)) }
// endregion

// region quiz-return
fun quizReturn(words: List<String>): List<Int> = words.map {
    if (it.isEmpty()) return@map -1
    it.length
}
// endregion

// region notifier
class Notifier {
    private val rules = mutableListOf<Pair<(Reading) -> Boolean, (Reading) -> String>>()

    fun rule(matches: (Reading) -> Boolean, message: (Reading) -> String): Notifier {
        rules += matches to message
        return this
    }

    fun check(readings: List<Reading>, send: (String) -> Unit) {
        for (reading in readings) {
            for ((matches, message) in rules) {
                if (matches(reading)) send(message(reading))
            }
        }
    }
}

data class Reading(val room: String, val celsius: Int)

fun isFreezing(reading: Reading): Boolean = reading.celsius <= 0

fun hotterThan(limit: Int): (Reading) -> Boolean = { it.celsius > limit }

fun alerts(readings: List<Reading>): List<String> {
    val sent = mutableListOf<String>()
    Notifier()
        .rule(::isFreezing) { "${it.room} 동파 주의" }
        .rule(hotterThan(28)) { "${it.room} ${it.celsius}도" }
        .check(readings, sent::add)
    return sent
}
// endregion
