package crash

// region checkout
class Order(val name: String, val count: Int)

fun priceOf(order: Order): Int {
    require(order.count > 0) { "0개는 못 팔아요: ${order.name}" }
    return order.count * 5_000
}

fun checkout(orders: List<Order>): Int =
    orders.sumOf { priceOf(it) }

fun main() {
    println(checkout(listOf(Order("라떼", 2), Order("모카", 0))))
}
// endregion
