// 노트: 10-07_타입_별칭(typealias)
package core.types

// region basic
typealias PriceTable = Map<String, Int>
typealias OrderCheck = (menu: String, count: Int) -> Boolean

fun cheapest(prices: PriceTable): String? = prices.minByOrNull { it.value }?.key

fun acceptAll(orders: PriceTable, check: OrderCheck): Boolean = orders.all { (menu, count) -> check(menu, count) }
// endregion

// region same-type
fun sameType(): String? {
    val plain: Map<String, Int> = mapOf("라테" to 4_500, "차" to 4_000)
    val table: PriceTable = plain
    return cheapest(plain) + cheapest(table)
}
// endregion

// region no-protection
typealias UserId = Long
typealias OrderId = Long

fun cancel(user: UserId, order: OrderId): String = "사용자 ${user}의 주문 $order 취소"
// endregion

// region value-class
@kotlin.jvm.JvmInline
value class SafeUserId(val value: Long)

@kotlin.jvm.JvmInline
value class SafeOrderId(val value: Long)

fun cancelSafely(user: SafeUserId, order: SafeOrderId): String = "사용자 ${user.value}의 주문 ${order.value} 취소"
// endregion

// region generic
typealias Grouped<T> = Map<String, List<T>>

fun <T> countAll(groups: Grouped<T>): Int = groups.values.sumOf { it.size }
// endregion

// region nested
class SeatMap {
    typealias Row = List<Boolean>

    private val rows = mutableListOf<Row>()

    fun addRow(row: Row) {
        rows += row
    }

    fun emptySeats(): Int = rows.sumOf { row -> row.count { taken -> !taken } }
}

fun frontRow(): SeatMap.Row = listOf(true, false, false)
// endregion
