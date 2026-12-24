import kotlin.test.Test
import kotlin.test.assertEquals

class DiscountTest {
    // region after
    @Test
    fun dropsBelowOneWonEverywhere() {
        assertEquals("682원", discountLabel(4_550, 0.15))
        assertEquals("1,365원", discountLabel(9_100, 0.15))
    }
    // endregion
}
