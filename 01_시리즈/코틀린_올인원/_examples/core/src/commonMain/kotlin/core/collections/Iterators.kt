// Iterator와 for 루프의 동작 (노트 18-03_Iterator와_for_루프의_동작)
@file:Suppress("RETURN_VALUE_NOT_USED") // 결과를 버리는 모습을 일부러 보여 주는 예제

package core.collections

// region smallest
fun spellFor(words: List<String>): String {
    var line = ""
    for (word in words) line += word
    return line
}

fun spellIterator(words: List<String>): String {
    var line = ""
    val iterator = words.iterator()
    while (iterator.hasNext()) {
        val word = iterator.next()
        line += word
    }
    return line
}
// endregion

// region countdown
class Countdown(private val start: Int) : Iterable<Int> {
    override fun iterator(): Iterator<Int> = object : Iterator<Int> {
        private var next = start

        override fun hasNext(): Boolean = next > 0

        override fun next(): Int {
            if (!hasNext()) throw NoSuchElementException("더 셀 수가 없어요")
            return next--
        }
    }
}
// endregion

// region operator-only
class Week(val days: List<String>)

operator fun Week.iterator(): Iterator<String> = days.iterator()
// endregion

// region one-way
fun oneWay(): List<Boolean> {
    val iterator = listOf(1, 2).iterator()
    while (iterator.hasNext()) iterator.next()
    return listOf(iterator.hasNext(), listOf(1, 2).iterator().hasNext())
}
// endregion

// region remove-while-looping
fun removeWrong(numbers: MutableList<Int>) {
    for (number in numbers) {
        if (number % 2 == 0) numbers.remove(number)
    }
}

fun removeByIterator(numbers: MutableList<Int>) {
    val iterator = numbers.iterator()
    while (iterator.hasNext()) {
        if (iterator.next() % 2 == 0) iterator.remove()
    }
}

fun removeAllEven(numbers: MutableList<Int>) {
    numbers.removeAll { it % 2 == 0 }
}
// endregion

// region with-index
fun numbered(items: List<String>): List<String> = buildList {
    for ((index, item) in items.withIndex()) add("${index + 1}. $item")
}
// endregion
