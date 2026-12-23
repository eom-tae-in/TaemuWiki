// 패러다임 선택과 혼용 (노트 20-05_패러다임_선택과_혼용)
package core.paradigms

// region values
data class CartLine(val item: String, val price: Int, val count: Int)

sealed interface CouponCheck {
    data class Applied(val total: Int) : CouponCheck

    data class TooCheap(val needed: Int) : CouponCheck
}
// endregion

// region pure-rules
fun totalOf(lines: List<CartLine>): Int = lines.sumOf { it.price * it.count }

fun applyCoupon(total: Int, minimum: Int, discount: Int): CouponCheck =
    if (total < minimum) CouponCheck.TooCheap(minimum - total) else CouponCheck.Applied(total - discount)
// endregion

// region stateful-object
class ShoppingCart(private val save: (List<CartLine>) -> Unit) {
    private var lines: List<CartLine> = emptyList()

    fun add(line: CartLine) {
        lines = lines + line
        save(lines)
    }

    fun checkout(minimum: Int, discount: Int): CouponCheck = applyCoupon(totalOf(lines), minimum, discount)
}
// endregion

// region overdone
val overdone: (List<CartLine>) -> Int = { lines ->
    lines.map { it.price to it.count }.map { (price, count) -> price * count }.fold(0) { sum, next -> sum + next }
}

fun plain(lines: List<CartLine>): Int = lines.sumOf { it.price * it.count }
// endregion

// region loop-is-fine
fun firstRepeated(words: List<String>): String? {
    val seen = mutableSetOf<String>()
    for (word in words) {
        if (!seen.add(word)) return word
    }
    return null
}
// endregion
