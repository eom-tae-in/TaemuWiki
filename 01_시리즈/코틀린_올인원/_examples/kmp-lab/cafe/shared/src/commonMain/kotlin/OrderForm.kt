// region form
class OrderForm(private val app: String) {
    fun submit(order: Order): String =
        order.problem() ?: "[$app] ${order.menu} ${order.cups}잔을 보냈어요"
}
// endregion
