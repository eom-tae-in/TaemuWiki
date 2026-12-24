package exercise.cafe

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.dao.id.IntIdTable
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.andWhere
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

interface Orders {
    suspend fun add(order: NewOrder): Order
    suspend fun find(id: Int): Order?

    /** 먼저 들어온 것부터. [status]가 null이면 모두 */
    suspend fun list(status: Status? = null): List<Order>

    /** 지금 [from]일 때만 [to]로 바꿔요. 바꿨으면 true */
    suspend fun move(id: Int, from: Status, to: Status): Boolean
}

object OrderTable : IntIdTable("orders") {
    val menu = varchar("menu", length = 50)
    val cups = integer("cups")
    val status = enumerationByName<Status>("status", length = 20)
}

class DbOrders(
    private val database: Database,
    private val io: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(10),
) : Orders {
    override suspend fun add(order: NewOrder): Order = query {
        val id = OrderTable.insertAndGetId {
            it[menu] = order.menu
            it[cups] = order.cups
            it[status] = Status.WAITING
        }
        Order(id.value, order.menu, order.cups, Status.WAITING)
    }

    override suspend fun find(id: Int): Order? = query {
        OrderTable.selectAll().where { OrderTable.id eq id }.singleOrNull()?.toOrder()
    }

    override suspend fun list(status: Status?): List<Order> = query {
        val rows = OrderTable.selectAll().orderBy(OrderTable.id)
        if (status != null) rows.andWhere { OrderTable.status eq status }
        rows.map { it.toOrder() }
    }

    override suspend fun move(id: Int, from: Status, to: Status): Boolean = query {
        val changed = OrderTable.update({ (OrderTable.id eq id) and (OrderTable.status eq from) }) {
            it[status] = to
        }
        changed == 1
    }

    private suspend fun <T> query(block: () -> T): T =
        withContext(io) { transaction(database) { block() } }
}

private fun ResultRow.toOrder() = Order(
    id = this[OrderTable.id].value,
    menu = this[OrderTable.menu],
    cups = this[OrderTable.cups],
    status = this[OrderTable.status],
)
