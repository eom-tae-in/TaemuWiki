package numbers

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class JvmTest {
    @Test
    fun numberKindsAreKept() {
        assertEquals("1.0000001", "${tenTimes(0.1f)}")
        assertEquals("정수", kindOf(1))
        assertEquals(2, distinctPrices().size)
    }

    @Test
    fun outsideIsAnException() {
        assertFailsWith<IndexOutOfBoundsException> { writeOutside() }
        assertFailsWith<IndexOutOfBoundsException> { letterOutside("라떼") }
    }

    @Test
    fun inlineFlagsWork() {
        assertEquals(true, hasCoffee("Iced COFFEE"))
    }
}
