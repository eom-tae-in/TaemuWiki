package cafe

// region tidy
data class OrderLine(val menu: String, val price: Int, val count: Int) {
    val amount: Int
        get() = price * count
}

fun receipt(lines: List<OrderLine>, customer: String?, discount: Int = 0): String {
    val body = lines.filter { it.count > 0 }.joinToString { "${it.menu} ${it.count}개" }
    val total = lines.sumOf { it.amount } - discount
    return "${customer ?: "손님"}: $body 합계 ${total}원"
}
// endregion
