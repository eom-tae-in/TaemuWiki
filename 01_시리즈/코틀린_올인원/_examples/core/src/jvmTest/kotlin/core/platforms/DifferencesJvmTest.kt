package core.platforms

import kotlin.test.Test
import kotlin.test.assertEquals

class DifferencesJvmTest {
    @Test
    fun jvmBehavior() {
        assertEquals("5.0", priceText(5.0))
        assertEquals("1.0E10", priceText(1e10))
        assertEquals(false, isFraction(1))
        assertEquals("범위 밖", fromArray(intArrayOf(1, 2), 5))
        assertEquals("java.lang.Object", looksOf(Any()))
    }
}
