package cafe

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import java.sql.Connection
import java.sql.ResultSet
import javax.sql.DataSource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class Order(val menu: String, val cups: Int, val memo: String?)

// region query
fun Connection.ordersOf(menu: String): List<Order> =
    prepareStatement("select menu, cups, memo from orders where menu = ?")
        .use { statement ->
            statement.setString(1, menu)
            statement.executeQuery().use { rows ->
                buildList { while (rows.next()) add(rows.toOrder()) }
            }
        }

private fun ResultSet.toOrder() =
    Order(getString("menu"), getInt("cups"), getString("memo"))
// endregion

fun Connection.add(order: Order) {
    prepareStatement("insert into orders(menu, cups, memo) values (?, ?, ?)").use { statement ->
        statement.setString(1, order.menu)
        statement.setInt(2, order.cups)
        statement.setString(3, order.memo)
        statement.executeUpdate()
    }
}

// region pool
fun openPool(url: String, size: Int, patience: Duration = 30.seconds) =
    HikariDataSource(HikariConfig().apply {
        jdbcUrl = url
        maximumPoolSize = size
        connectionTimeout = patience.inWholeMilliseconds
    })
// endregion

// region lane
class Database(private val pool: DataSource, poolSize: Int) {
    private val lane = Dispatchers.IO.limitedParallelism(poolSize)

    suspend fun <T> use(block: (Connection) -> T): T =
        withContext(lane) { pool.connection.use(block) }

    suspend fun <T> transaction(block: (Connection) -> T): T =
        use { connection -> connection.atomically(block) }
}
// endregion

// region transaction
fun <T> Connection.atomically(block: (Connection) -> T): T {
    autoCommit = false
    try {
        return block(this).also { commit() }
    } catch (failure: Throwable) {
        rollback()
        throw failure
    } finally {
        autoCommit = true
    }
}
// endregion
