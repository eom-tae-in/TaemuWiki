// 컬렉션 필터링 (노트 18-05_컬렉션_필터링)
@file:Suppress("RETURN_VALUE_NOT_USED") // 결과를 버리는 모습을 일부러 보여 주는 예제

package core.collections

// region smallest
val cheap: List<Book> = books.filter { it.price < 10_000 }
val notPoems: List<Book> = books.filterNot { "시" in it.tags }
// endregion

// region narrow-types
val mixed: List<Any?> = listOf(1, "둘", null, "넷", 5.0)
val strings: List<String> = mixed.filterIsInstance<String>()
val present: List<Any> = mixed.filterNotNull()
// endregion

// region partition
fun split(scores: List<Int>): Pair<List<Int>, List<Int>> {
    val (passed, failed) = scores.partition { it >= 60 }
    return passed to failed
}
// endregion

// region any-all-none
fun checks(scores: List<Int>): String {
    val anyPerfect = scores.any { it == 100 }
    val allPassed = scores.all { it >= 60 }
    val noneZero = scores.none { it == 0 }
    return "만점 있음 $anyPerfect, 모두 통과 $allPassed, 0점 없음 $noneZero"
}
// endregion

// region stops-early
fun stopsEarly(): List<Int> {
    val seen = mutableListOf<Int>()
    listOf(1, 5, 9).any { seen += it; it > 3 }
    return seen
}
// endregion

// region vacuous
fun canShip(items: List<Book>): Boolean = items.isNotEmpty() && items.all { it.price > 0 }
// endregion

// region in-place
fun inPlace(): Pair<List<Int>, List<Int>> {
    val numbers = mutableListOf(1, 2, 3, 4)
    val filtered = numbers.filter { it > 2 }
    numbers.retainAll { it > 3 }
    return filtered to numbers
}
// endregion
