package cafe

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PowerAssertTest {
    private val order = Order("다온", listOf(4500, 5000))

    private fun messageOf(block: () -> Unit): String = assertFailsWith<AssertionError>(block = block).message!!.trim()

    @Test
    fun showsEveryStep() = assertEquals(
        """
        assertTrue(order.total > 10_000)
                   |     |     |
                   |     9500  false
                   Order(guest=다온, prices=[4500, 5000])
        """.trimIndent(),
        messageOf { assertTrue(order.total > 10_000) },
    )

    @Test
    fun skippedPartHasNoValue() {
        val message = messageOf { assert(order.guest == "가람" && order.total > 10_000) }
        assertContains(message, "\"다온\"  false")
        assertFalse("9500" in message)
    }

    @Test
    fun variableHidesTheReason() {
        val expensive = order.total > 10_000
        assertEquals("assertTrue(expensive)\n           |\n           false", messageOf { assertTrue(expensive) })
    }

    @Test
    fun assertEqualsShowsBoth() {
        val message = messageOf { assertEquals(10_000, order.total) }
        assertContains(message, "Order(guest=다온, prices=[4500, 5000])")
        assertContains(message, "expected: <10000> but was: <9500>")
    }

    @Test
    fun findingsAreCollected() {
        // region soft
        val message = messageOf {
            checkAll {
                check(order.guest.isEmpty())
                check(order.prices.size == 3) { "잔 수" }
                check(order.total > 0)
            }
        }
        // endregion
        assertContains(message, "check(order.guest.isEmpty())")
        assertContains(message, "check(order.prices.size == 3)")
        assertFalse("check(order.total > 0)" in message)
    }

    @Test
    fun annotatedFunctionNeedsNoSetting() =
        assertContains(messageOf { mustHold(order.total > 10_000) }, "9500  false")
}
