package core.platforms

import kotlin.test.Test
import kotlin.test.assertEquals

class DifferencesJsTest {
    @Test
    fun jsBehavior() {
        assertEquals("5", priceText(5.0))
        assertEquals("10000000000", priceText(1e10))
        assertEquals(true, isFraction(1))   // 숫자 타입이 하나뿐이다
        assertEquals(true, isWhole(1.0))
        assertEquals(true, isWhole(2.5))    // 소수점이 있어도 Int라고 답한다
        assertEquals("undefined", fromArray(intArrayOf(1, 2), 5))
        assertEquals("[object Object]", looksOf(Ticket()))
    }
}
