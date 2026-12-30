// region order
data class Order(val menu: String, val cups: Int)

fun Order.problem(): String? = when {
    menu.isBlank() -> "메뉴를 골라 주세요"
    cups !in 1..20 -> "한 번에 20잔까지예요"
    else -> null
}
// endregion
