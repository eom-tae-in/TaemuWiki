// 시퀀스와 컬렉션 선택 기준 (노트 18-10_시퀀스와_컬렉션_선택_기준)
package core.collections

// region count-calls
class Calls {
    var transform: Int = 0
    var check: Int = 0
}

fun firstMatchByList(numbers: List<Int>, calls: Calls): Int? =
    numbers.map { calls.transform++; it * 3 }.firstOrNull { calls.check++; it > 20 }

fun firstMatchBySequence(numbers: List<Int>, calls: Calls): Int? =
    numbers.asSequence().map { calls.transform++; it * 3 }.firstOrNull { calls.check++; it > 20 }
// endregion

// region one-step
fun oneStep(numbers: List<Int>): List<Int> = numbers.map { it * 3 }
// endregion

// region combined
fun lengthsInTwoSteps(words: List<String>): List<Int> = words.map { it.trim() }.map { it.length }

fun lengthsInOneStep(words: List<String>): List<Int> = words.map { it.trim().length }
// endregion

// region leaking
class Report(private val rows: MutableList<Int>) {
    fun lazyRows(): Sequence<Int> = rows.asSequence().filter { it > 0 }

    fun rows(): List<Int> = rows.filter { it > 0 }
}
// endregion
