// 노트: 09-02_val과_var
package core.basics

// region basic
fun cartTotal(): Int {
    val unitPrice = 3_000
    var total = 0
    total += unitPrice * 2
    total += unitPrice
    return total
}
// endregion

// region deferred
fun shippingLabel(total: Int): String {
    val fee: Int
    if (total >= 30_000) {
        fee = 0
    } else {
        fee = 3_000
    }
    return "배송비 ${fee}원"
}
// endregion

// region as-expression
fun shippingLabelShort(total: Int): String {
    val fee = if (total >= 30_000) 0 else 3_000
    return "배송비 ${fee}원"
}
// endregion

// region read-only-view
fun viewAfterAdding(): List<String> {
    val cart = mutableListOf("라테")
    val view: List<String> = cart
    cart.add("쿠키")
    return view
}

fun copyAfterAdding(): List<String> {
    val cart = mutableListOf("라테")
    val snapshot = cart.toList()
    cart.add("쿠키")
    return snapshot
}
// endregion

// region changing-val
class Clock(private val readings: List<Int>) {
    private var index = 0
    val now: Int
        get() = readings[index++]
}

fun readTwice(clock: Clock): Pair<Int, Int> = Pair(clock.now, clock.now)
// endregion

// region const
const val MAX_CART_SIZE = 20
val supportedCoupons = listOf("WELCOME", "SPRING")
// endregion

// region var-to-val
fun membershipWithVar(points: Int): String {
    var grade = "일반"
    if (points >= 1_000) grade = "우수"
    if (points >= 5_000) grade = "최우수"
    return grade
}

fun membershipWithVal(points: Int): String {
    val grade = when {
        points >= 5_000 -> "최우수"
        points >= 1_000 -> "우수"
        else -> "일반"
    }
    return grade
}
// endregion

// region val-quiz
fun valQuiz(): String {
    val numbers = mutableListOf(1, 2)
    var current = numbers
    current.add(3)
    current = mutableListOf(9)
    current.add(10)
    return "$numbers / $current"
}
// endregion
