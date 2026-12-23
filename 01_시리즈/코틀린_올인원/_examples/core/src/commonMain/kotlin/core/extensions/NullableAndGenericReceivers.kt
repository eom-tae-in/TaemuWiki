// 노트: 16-04_nullable_수신_객체와_제네릭_확장
package core.extensions

// region nullable
fun String?.orGuest(): String = if (this.isNullOrBlank()) "손님" else this

fun orGuestExamples(): List<String> = listOf("다온".orGuest(), null.orGuest(), "  ".orGuest())
// endregion

// region two-doors
fun String?.lengthOrZero(): Int = this?.length ?: 0

fun nullableCallExamples(name: String?): List<Int?> = listOf(name?.length, name?.lengthOrZero(), name.lengthOrZero())
// endregion

// region generic
fun <T> List<T>.ends(): Pair<T, T>? = if (isEmpty()) null else first() to last()

fun <T : Comparable<T>> List<T>.isSorted(): Boolean = zipWithNext().all { (left, right) -> left <= right }
// endregion

// region specific
fun List<Int>.average2(): Int = if (isEmpty()) 0 else sum() / size
// endregion

// region generic-self
class Draft {
    val lines = mutableListOf<String>()
}

fun <T : Any> T.logged(log: MutableList<String>, name: String): T {
    log += "$name 준비됨"
    return this
}

fun loggedExample(): Pair<List<String>, Int> {
    val log = mutableListOf<String>()
    val draft: Draft = Draft().logged(log, "초안")
    draft.lines += "첫 줄"
    return log to draft.lines.size
}
// endregion

// region companion
class Temperature private constructor(val celsius: Int) {
    companion object {
        fun ofCelsius(value: Int): Temperature = Temperature(value)
    }
}

fun Temperature.Companion.ofFahrenheit(value: Int): Temperature = ofCelsius((value - 32) * 5 / 9)

val warm: Int = Temperature.ofFahrenheit(77).celsius
// endregion
