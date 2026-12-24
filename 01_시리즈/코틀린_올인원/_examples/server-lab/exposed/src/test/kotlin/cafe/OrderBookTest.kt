package cafe

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

class OrderBookTest {
    private val database = openCafe()
    private val book = OrderBook(database)
    private val stone = database.addGuest("돌")

    @Test
    fun ordersComeBackAsLines() {
        book.place(stone, OrderLine("라테", 3, memo = null))
        book.place(stone, OrderLine("모카", 1, memo = "얼음 적게"))

        assertEquals(listOf(OrderLine("라테", 3, null)), book.bigOrders(atLeast = 2))
        assertEquals(mapOf("돌" to 4), book.cupsByGuest())
    }

    @Test
    fun addingACupChangesOneRow() {
        val id = book.place(stone, OrderLine("라테", 1, memo = null))

        assertTrue(book.addCup(id))
        assertFalse(book.addCup(id + 100))
        assertEquals(2, book.bigOrders(atLeast = 0).single().cups)
    }

    @Test
    fun quotesStayInsideTheValue() {
        book.place(stone, OrderLine("라테", 1, memo = null))
        val sent = database.sqlOf {
            val trick = "' or '1'='1"
            assertEquals(0, Orders.selectAll().where { Orders.menu eq trick }.count())
        }
        assertTrue("'' or ''1''=''1" in sent.single())
    }

    @Test
    fun aLongNameStopsBeforeTheDatabase() {
        assertFailsWith<IllegalArgumentException> { database.addGuest("가".repeat(60)) }
    }

    // region sql
    @Test
    fun theSqlLooksLikeTheCode() {
        val sent = database.sqlOf {
            Orders.select(Orders.menu).where { Orders.cups greaterEq 2 }.toList()
        }
        assertEquals(
            "SELECT ORDERS.MENU FROM ORDERS WHERE ORDERS.CUPS >= 2",
            sent.single(),
        )
    }
    // endregion
}
