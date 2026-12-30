// region rule
const val COUPON_LIMIT = 3_000

fun couponDiscount(total: Int, percent: Int): Int {
    require(percent in 0..100) { "할인율은 0에서 100까지예요: $percent" }
    val discount = total * percent / 100
    return minOf(discount, COUPON_LIMIT)
}
// endregion

// region receipt
fun couponReceipt(where: String): String {
    val totals = listOf(4_550, 12_990, 48_000)
    return totals.joinToString(prefix = "$where: ") { total ->
        "${total}원에서 ${couponDiscount(total, 15)}원"
    }
}
// endregion
