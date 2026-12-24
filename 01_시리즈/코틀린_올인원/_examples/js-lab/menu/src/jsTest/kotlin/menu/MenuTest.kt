package menu

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MenuTest {
    private val latte = MenuItem("라떼", 5_000)

    @Test
    fun addsUp() {
        val cart = Cart().apply { add(latte); add(latte, 2) }
        assertEquals(15_000, cart.total)
        assertEquals(4_500, discounted(5_000))
    }

    @Test
    fun theDoorChecksTypes() {
        assertEquals(5_000, priceFrom(5_000))
        assertFailsWith<IllegalArgumentException> { priceFrom("5000") }
        assertFailsWith<IllegalArgumentException> { priceFrom(undefined) }
    }

    @Test
    fun bigNumbersStayWhole() {
        assertEquals("bigint", jsTypeOf(orderNumber().asDynamic()))
        assertEquals("9007199254740993", orderNumber().toString())
    }
}
