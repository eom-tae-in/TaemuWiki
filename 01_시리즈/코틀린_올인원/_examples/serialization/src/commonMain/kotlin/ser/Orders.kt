// 노트: 36-02_kotlinx.serialization_기초
package ser

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// region types
@Serializable
data class OrderItem(val menu: String, val count: Int) {
    init {
        require(count > 0) { "수량은 1부터예요: $count" }
    }
}

@Serializable
data class Order(val number: Int, val items: List<OrderItem>, val memo: String?)
// endregion

// region both-ways
fun Order.toJson(): String = Json.encodeToString(this)

fun orderOf(text: String): Order = Json.decodeFromString(text)
// endregion

// region receive
sealed interface Received {
    data class Accepted(val order: Order) : Received
    data object Rejected : Received
}

fun receive(text: String): Received =
    try {
        Received.Accepted(orderOf(text))
    } catch (problem: IllegalArgumentException) {
        Received.Rejected
    }
// endregion
