package cafe

import kotlinx.serialization.Serializable

// region orders
@Serializable
data class Order(val id: Int, val menu: String, val cups: Int)

@Serializable
data class NewOrder(val menu: String, val cups: Int = 1) {
    init { require(cups in 1..10) { "한 번에 열 잔까지예요" } }
}

interface Orders {
    suspend fun all(): List<Order>
    suspend fun find(id: Int): Order?
    suspend fun add(order: NewOrder): Order
}
// endregion
