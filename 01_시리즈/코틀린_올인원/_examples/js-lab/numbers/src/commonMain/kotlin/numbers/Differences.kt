package numbers

// region float
fun tenTimes(step: Float): Float {
    var sum = 0f
    repeat(10) { sum += step }
    return sum
}
// endregion

// region kind
fun kindOf(value: Any): String = when (value) {
    is Double -> "소수"
    is Int -> "정수"
    is Long -> "긴 정수"
    else -> "다른 것"
}

fun distinctPrices(): Set<Any> = setOf(5000, 5000.0)
// endregion

// region outside
fun writeOutside(): Int {
    val seats = arrayOf("돌이")
    seats[3] = "순이"
    return seats.size
}

fun letterOutside(word: String): Char = word[word.length + 5]
// endregion

// region nothing
fun lengthOf(name: String?): Int = name!!.length

/** 예외의 종류는 믿고, 예외의 글은 믿지 않는다 */
fun safeLength(name: String?): String =
    try { "${lengthOf(name)}" } catch (e: NullPointerException) { "이름 없음" }
// endregion

// region pattern
fun hasCoffee(text: String): Boolean =
    Regex("(?i)coffee").containsMatchIn(text)

fun hasCoffeeAnywhere(text: String): Boolean =
    Regex("coffee", RegexOption.IGNORE_CASE).containsMatchIn(text)
// endregion

// region won
/** 돈은 원 단위 정수로, 여러 플랫폼이 나눠 쓰는 번호는 글자로 */
data class Receipt(val orderId: String, val totalWon: Int)

fun receiptOf(orderNumber: Long, priceWon: Int, count: Int): Receipt =
    Receipt(orderNumber.toString(), timesExact(priceWon, count))

/** 넘치면 조용히 뒤집히지 않고 예외를 던진다. 어디서나 같다 */
fun timesExact(price: Int, count: Int): Int {
    val total = price.toLong() * count
    require(total in Int.MIN_VALUE..Int.MAX_VALUE) { "너무 큰 금액: $total" }
    return total.toInt()
}
// endregion
