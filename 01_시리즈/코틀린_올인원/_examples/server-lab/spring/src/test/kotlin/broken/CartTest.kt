package broken

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.data.repository.findByIdOrNull
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.test.context.ContextConfiguration

@DataJpaTest
@ContextConfiguration(classes = [BrokenApplication::class])
class CartTest(
    private val carts: Carts,
    private val safeCarts: SafeCarts,
    private val entities: TestEntityManager,
    private val database: JdbcClient,
) {
    private fun startNewRequest() {
        entities.flush()
        entities.clear()
    }

    private fun rows(table: String): List<String> =
        database.sql("select menu, cups from $table order by id").query { row, _ -> "${row.getString(1)} ${row.getInt(2)}잔" }.list()

    // region stays
    @Test
    fun theLineStaysWithZeroCups() {
        val cart = Cart().apply { lines += CartLine("라테", 1, this) }
        val id = carts.save(cart).id!!
        startNewRequest()

        val removed = carts.findByIdOrNull(id)!!.takeOne("라테")
        startNewRequest()

        assertFalse(removed)
        assertEquals(listOf("라테 0잔"), rows("cart_line"))
    }
    // endregion

    // region merged
    @Test
    fun twoSameLinesBecomeOne() {
        val cart = Cart()
        repeat(2) { cart.lines += CartLine("라테", 1, cart) }
        assertEquals(1, cart.lines.size)
    }
    // endregion

    // region safe
    @Test
    fun theLineIsGone() {
        val cart = SafeCart()
        repeat(2) { cart.lines += SafeCartLine("라테", 1, cart) }
        val id = safeCarts.save(cart).id!!
        startNewRequest()

        assertTrue(safeCarts.findByIdOrNull(id)!!.takeOne("라테"))
        startNewRequest()

        assertEquals(listOf("라테 1잔"), rows("safe_cart_line"))
    }
    // endregion
}
