package cafe

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.dao.id.IntIdTable
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.r2dbc.R2dbcDatabase
import org.jetbrains.exposed.v1.r2dbc.SchemaUtils
import org.jetbrains.exposed.v1.r2dbc.insert
import org.jetbrains.exposed.v1.r2dbc.selectAll
import org.jetbrains.exposed.v1.r2dbc.transactions.suspendTransaction

private object Orders : IntIdTable("orders") {
    val menu = varchar("menu", length = 50)
    val cups = integer("cups")
}

class ExposedReactiveTest {
    private val database = R2dbcDatabase.connect("r2dbc:h2:mem:///exposed;DB_CLOSE_DELAY=-1")

    // region find
    private suspend fun bigOrders(atLeast: Int): List<String> =
        suspendTransaction(database) {
            Orders.selectAll()
                .where { Orders.cups greaterEq atLeast }
                .map { row -> row[Orders.menu] }   // Flow의 map이다
                .toList()
        }
    // endregion

    @Test
    fun theSameTableWorksWithSuspend(): Unit = runBlocking {
        suspendTransaction(database) {
            SchemaUtils.create(Orders)
            Orders.insert { it[menu] = "라테"; it[cups] = 3 }
            Orders.insert { it[menu] = "모카"; it[cups] = 1 }
        }
        assertEquals(listOf("라테"), bigOrders(atLeast = 2))
    }
}
