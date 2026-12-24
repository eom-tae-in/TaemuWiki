package cafe

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class MemoryOrders(vararg first: NewOrder) : Orders {
    private val guard = Mutex()
    private val orders = mutableListOf<Order>()

    init { first.forEach(::append) }

    override suspend fun all(): List<Order> = guard.withLock { orders.toList() }

    override suspend fun find(id: Int): Order? = guard.withLock { orders.find { it.id == id } }

    override suspend fun add(order: NewOrder): Order = guard.withLock { append(order) }

    private fun append(order: NewOrder): Order =
        Order(orders.size + 1, order.menu, order.cups).also(orders::add)
}
