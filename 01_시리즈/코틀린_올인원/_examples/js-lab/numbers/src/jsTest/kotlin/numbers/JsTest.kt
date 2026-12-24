package numbers

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue

class JsTest {
    @Test
    fun numberKindsAreLost() {
        assertEquals("0.9999999999999999", "${tenTimes(0.1f)}")
        assertEquals("소수", kindOf(1))
        assertEquals("긴 정수", kindOf(1L))
        assertEquals(1, distinctPrices().size)
    }

    @Test
    fun outsideIsSilent() {
        assertEquals(4, writeOutside())
        assertEquals("\u0000", "${letterOutside("라떼")}")
    }

    @Test
    fun inlineFlagsFail() {
        assertFails { hasCoffee("Iced COFFEE") }
    }

    // region native
    @Test
    fun nativeErrorsAreNotExceptions() {
        val caught = assertFails { js("null").name }
        assertTrue(caught !is Exception)
        assertEquals("TypeError", caught.asDynamic().name)
    }
    // endregion
}
