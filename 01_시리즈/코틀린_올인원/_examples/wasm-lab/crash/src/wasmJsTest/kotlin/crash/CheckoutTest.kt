@file:OptIn(ExperimentalWasmJsInterop::class)

package crash

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

private fun messageOf(run: () -> Unit): String =
    js("{ try { run(); return '끝남' } catch (error) { return error.constructor.name } }")

class CheckoutTest {
    @Test
    fun zeroIsRejected() {
        val order = Order("모카", 0)
        val failure = assertFailsWith<IllegalArgumentException> { priceOf(order) }
        assertEquals("결제 모카×0: IllegalArgumentException, 0개는 못 팔아요: 모카", report("결제", order, failure))
    }

    @Test
    fun trapsPassThroughCatch() {
        assertEquals("RuntimeError", messageOf { nameLength() })
        assertEquals("끝남", messageOf { println("괜찮아요") })
    }

    @Test
    fun outsideOfAnArrayIsAnException() {
        assertEquals(0, thirdOrZero(intArrayOf(1, 2)))
        assertTrue(thirdOrZero(intArrayOf(1, 2, 3)) == 3)
    }
}
