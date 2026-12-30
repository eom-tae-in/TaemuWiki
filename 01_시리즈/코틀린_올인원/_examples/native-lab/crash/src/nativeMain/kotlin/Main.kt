// region crash
class Order(val menu: String, val table: Int?)

fun tableOf(order: Order): Int =
    order.table ?: error("${order.menu}: 자리가 없어요")

fun serve(orders: List<Order>) {
    for (order in orders) {
        val table = tableOf(order)
        println("${table}번에 ${order.menu}")
    }
}

fun main() = serve(listOf(Order("라떼", 7), Order("모카", null)))
// endregion
