package counter

import kotlin.test.Test
import kotlin.test.assertEquals

class CounterTest {
    @Test
    fun totals() {
        assertEquals(15_000, totalOf(Menu("라떼", 5_000), 3))
        assertEquals(Int.MIN_VALUE, total(Int.MAX_VALUE, 1) + 1)
    }
}
