package cafe

import io.r2dbc.spi.Connection
import io.r2dbc.spi.ConnectionFactory
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.reactive.asFlow
import kotlinx.coroutines.reactive.awaitFirstOrNull
import kotlinx.coroutines.reactive.awaitSingle
import kotlinx.coroutines.withContext

// region open
suspend fun <T> ConnectionFactory.use(block: suspend (Connection) -> T): T {
    val connection = create().awaitSingle()
    try {
        return block(connection)
    } finally {
        withContext(NonCancellable) { connection.close().awaitFirstOrNull() }
    }
}
// endregion

// region find
fun Connection.ordersOf(menu: String): Flow<Order> = flow {
    val result = createStatement(
        "select menu, cups, memo from orders where menu = $1",
    ).bind("$1", menu).execute().awaitSingle()

    val orders = result.map { row ->
        Order(
            menu = row.get("menu", String::class.java)!!,
            cups = row.get("cups", Int::class.javaObjectType)!!,
            memo = row.get("memo", String::class.java),
        )
    }
    emitAll(orders.asFlow())
}
// endregion

suspend fun Connection.run(sql: String) {
    createStatement(sql).execute().asFlow().collect { it.rowsUpdated.awaitFirstOrNull() }
}
