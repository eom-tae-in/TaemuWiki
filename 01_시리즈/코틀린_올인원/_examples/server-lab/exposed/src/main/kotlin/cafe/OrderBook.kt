package cafe

import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.plus
import org.jetbrains.exposed.v1.core.sum
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.core.innerJoin
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

data class OrderLine(val menu: String, val cups: Int, val memo: String?)

class OrderBook(private val database: Database) {
    // region place
    fun place(guestId: Int, line: OrderLine): Int = transaction(database) {
        val id = Orders.insertAndGetId {
            it[menu] = line.menu
            it[cups] = line.cups
            it[memo] = line.memo
            it[guest] = guestId
        }
        id.value
    }
    // endregion

    // region find
    fun bigOrders(atLeast: Int): List<OrderLine> = transaction(database) {
        Orders.selectAll()
            .where { Orders.cups greaterEq atLeast }
            .map { row ->
                OrderLine(row[Orders.menu], row[Orders.cups], row[Orders.memo])
            }
    }
    // endregion

    // region join
    fun cupsByGuest(): Map<String, Int> = transaction(database) {
        val total = Orders.cups.sum()
        (Orders innerJoin Guests)
            .select(Guests.name, total)
            .groupBy(Guests.name)
            .associate { row -> row[Guests.name] to (row[total] ?: 0) }
    }
    // endregion

    // region update
    fun addCup(orderId: Int): Boolean = transaction(database) {
        val changed = Orders.update({ Orders.id eq orderId }) {
            it.update(cups, cups + 1)
        }
        changed == 1
    }
    // endregion
}
