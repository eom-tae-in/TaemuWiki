package cafe

import java.sql.SQLException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.dao.with
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

class ExposedTrapsTest {
    private val database = openCafe()
    private val stone = database.addGuest("돌")
    private val book = OrderBook(database)

    private fun insertOrder(name: String) = Orders.insert {
        it[menu] = name
        it[cups] = 1
        it[guest] = stone
    }

    // region lazy
    @Test
    fun aQueryDoesNotRunUntilItIsRead() {
        val query = transaction(database) { Orders.selectAll() }

        val failure = assertFailsWith<IllegalStateException> { query.toList() }
        assertEquals("No transaction in context.", failure.message)
    }
    // endregion

    // region retry
    @Test
    fun aFailedBlockRunsThreeTimes() {
        var lettersSent = 0
        assertFailsWith<SQLException> {
            transaction(database) {
                lettersSent++   // 편지를 보낸다고 하자
                exec("insert into nowhere values (1)")
            }
        }
        assertEquals(3, lettersSent)
    }
    // endregion

    @Test
    fun oneAttemptMeansOnce() {
        var lettersSent = 0
        assertFailsWith<SQLException> {
            transaction(database) {
                maxAttempts = 1
                lettersSent++
                exec("insert into nowhere values (1)")
            }
        }
        assertEquals(1, lettersSent)
    }

    @Test
    fun ourOwnExceptionsAreNotRetriedButRolledBack() {
        var runs = 0
        assertFailsWith<IllegalStateException> {
            transaction(database) {
                runs++
                insertOrder("라테")
                error("재고가 없어요")
            }
        }
        assertEquals(1, runs)
        assertEquals(emptyList(), book.bigOrders(atLeast = 0))
    }

    // region nested
    @Test
    fun aFailedInnerBlockLeavesItsRows() {
        transaction(database) {
            insertOrder("라테")
            runCatching {
                transaction(database) {
                    insertOrder("쿠폰 커피")
                    error("쿠폰이 지났어요")
                }
            }
        }
        val menus = book.bigOrders(atLeast = 0).map { it.menu }
        assertEquals(listOf("라테", "쿠폰 커피"), menus)
    }
    // endregion

    // region n-plus-one
    @Test
    fun askingEachGuestOneByOne() {
        listOf("멩", "이").forEach { name ->
            val guest = database.addGuest(name)
            book.place(guest, OrderLine("라테", 1, memo = null))
        }
        val oneByOne = database.sqlOf {
            CafeOrder.all().forEach { it.guest.name }
        }
        val together = database.sqlOf {
            CafeOrder.all().with(CafeOrder::guest).forEach { it.guest.name }
        }
        assertEquals(3, oneByOne.size)   // 주문 1번, 손님 2번
        assertEquals(2, together.size)
    }
    // endregion

    // region dao
    @Test
    fun changingAnEntityBecomesAnUpdate() {
        val id = book.place(stone, OrderLine("라테", 1, memo = null))
        val sent = database.sqlOf {
            CafeOrder[id].cups = 7
        }
        assertEquals("UPDATE ORDERS SET CUPS=7 WHERE ID = $id", sent.last())
    }
    // endregion

    @Test
    fun anEntityOutsideATransactionCannotAsk() {
        val id = book.place(stone, OrderLine("라테", 1, memo = null))
        val order = transaction(database) { CafeOrder[id] }

        assertEquals("라테", order.menu)
        assertFailsWith<IllegalStateException> { order.guest }
        assertEquals(1, transaction(database) { Orders.selectAll().where { Orders.id eq id }.count() })
    }
}
