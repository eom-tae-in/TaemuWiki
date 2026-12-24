package numbers

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** 어느 플랫폼에서나 같아야 하는 것 */
class SameTest {
    @Test
    fun overflowIsTheSame() {
        assertEquals(Int.MIN_VALUE, Int.MAX_VALUE + 1)
        assertEquals(-67_153_019, 123_456_789 * 987_654_321)
        assertEquals("9007199254740993", 9_007_199_254_740_993.toString())
    }

    @Test
    fun exceptionKindsAreTheSame() {
        assertFailsWith<NullPointerException> { lengthOf(null) }
        assertEquals("이름 없음", safeLength(null))
        assertFailsWith<IndexOutOfBoundsException> { listOf(1)[3] }
        assertFailsWith<NumberFormatException> { "오천".toInt() }
    }

    @Test
    fun safeShapesAreTheSame() {
        assertEquals(Receipt("9007199254740993", 15_000), receiptOf(9_007_199_254_740_993, 5_000, 3))
        assertFailsWith<IllegalArgumentException> { timesExact(Int.MAX_VALUE, 2) }
        assertEquals(true, hasCoffeeAnywhere("Iced COFFEE"))
    }
}
