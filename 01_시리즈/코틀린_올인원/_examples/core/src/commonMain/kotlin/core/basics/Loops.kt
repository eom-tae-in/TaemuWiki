// 노트: 09-07_반복문과_범위
package core.basics

// region sum
fun sumTo(last: Int): Int {
    var sum = 0
    for (number in 1..last) {
        sum += number
    }
    return sum
}
// endregion

// region ranges
fun ranges(): Map<String, List<Int>> = mapOf(
    "1..5" to (1..5).toList(),
    "1..<5" to (1..<5).toList(),
    "5 downTo 1" to (5 downTo 1).toList(),
    "1..10 step 4" to (1..10 step 4).toList(),
    "10 downTo 1 step 4" to (10 downTo 1 step 4).toList(),
    "5..1" to (5..1).toList(),
)
// endregion

// region progression
fun lastOfProgression(): Int = (1..10 step 4).last
// endregion

// region with-index
fun numberedLines(lines: List<String>): List<String> {
    val result = mutableListOf<String>()
    for ((index, line) in lines.withIndex()) {
        result += "${index + 1}: $line"
    }
    return result
}
// endregion

// region range-once
fun rangeIsReadOnce(): Int {
    var limit = 3
    var rounds = 0
    for (number in 1..limit) {
        limit = 100
        rounds++
    }
    return rounds
}
// endregion

// region while
fun weeksToSave(goal: Int, weekly: Int): Int {
    var saved = 0
    var weeks = 0
    while (saved < goal) {
        saved += weekly
        weeks++
    }
    return weeks
}

fun askUntilNumber(answers: Iterator<String>): Int {
    var tries = 0
    do {
        val answer = answers.next()
        tries++
    } while (answer.toIntOrNull() == null)
    return tries
}
// endregion

// region membership
fun isWorkingHour(hour: Int): Boolean = hour in 9..<18

fun isPassingScore(score: Double): Boolean = score in 60.0..100.0
// endregion

// region remove-while-iterating
fun removeShortNames(names: List<String>): List<String> = names.filter { it.length > 2 }
// endregion
