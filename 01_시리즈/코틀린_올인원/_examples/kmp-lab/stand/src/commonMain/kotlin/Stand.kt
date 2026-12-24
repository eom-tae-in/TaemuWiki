// region stand
class Stand(private val box: ReceiptBox) {
    fun sell(name: String, price: Int, percent: Int = 0): Int {
        val paid = price - couponDiscount(price, percent)
        box.save("$name ${won(paid)}")
        return paid
    }

    fun close(): String = "[$deviceName] " + box.all().joinToString(" / ")
}
// endregion

// region run
fun runStand(): String {
    val stand = Stand(openReceiptBox())
    val total = stand.sell("아메리카노", 4_550, percent = 15) +
        stand.sell("케이크 세트", 48_000, percent = 15)
    return stand.close() + " / 합계 ${won(total)}"
}
// endregion
