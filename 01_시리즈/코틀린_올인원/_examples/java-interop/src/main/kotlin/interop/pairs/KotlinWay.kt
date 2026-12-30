package interop.pairs

// region report
fun report(orders: List<Order>): List<String> =
    orders
        .filter { it.customer != null }
        .groupBy { it.customer }
        .mapValues { (_, theirs) -> theirs.sumOf { it.price } }
        .entries
        .sortedByDescending { it.value }
        .map { (customer, total) -> "$customer: ${total}원" }
// endregion

fun size(count: Int): String = if (count >= 10) "많음" else "적음"

fun describe(value: Any): String = when {
    value is String && value.isNotEmpty() -> "글 ${value.length}"
    value is Int && value > 0 -> "양수"
    value is Int -> "0 이하"
    else -> "모름"
}

fun cityOrUnknown(city: String?): String = city?.trim()?.ifEmpty { null } ?: "모름"

fun countdown(): String = buildString {
    for (i in 3 downTo 1) append(i).append(' ')
}

fun split(numbers: List<Int>): Pair<List<Int>, List<Int>> = numbers.partition { it % 2 == 0 }

fun sorted(orders: List<Order>): List<Order> =
    orders.sortedWith(compareBy<Order> { it.menu }.thenByDescending { it.price })

fun index(words: List<String>): Map<String, List<String>> {
    val result = mutableMapOf<String, MutableList<String>>()
    for (word in words) result.getOrPut(word.take(1)) { mutableListOf() }.add(word)
    return result
}

fun sumOfSquares(end: Int): Int = (0..<end).sumOf { it * it }

// region traps
fun sameText(): Boolean = String("라떼".toCharArray()) == String("라떼".toCharArray())

fun splitByDot(): List<String> = "2026.12.24".split(".")

fun splitByComma(): List<String> = "라떼,모카,,".split(",")

fun removeOne(): List<Int> {
    val numbers = mutableListOf(3, 2, 1)
    numbers.remove(1)
    return numbers
}
// endregion

fun nextLetter(): Any = 'a' + 1

fun byMenu(orders: List<Order>): Map<String, Order> = orders.associateBy { it.menu }

fun groupKeys(words: List<String>): List<String> = words.groupBy { it }.keys.toList()

fun listOrder(numbers: List<Int>): List<String> = buildList {
    numbers
        .filter { add("거르기 $it"); true }
        .map { add("바꾸기 $it"); it * 2 }
}

fun sequenceOrder(numbers: List<Int>): List<String> = buildList {
    numbers.asSequence()
        .filter { add("거르기 $it"); true }
        .map { add("바꾸기 $it"); it * 2 }
        .toList()
}

fun rawText(): String = """
    첫 줄
      둘째 줄\t끝
""".trimIndent()
