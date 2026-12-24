package cafe

import kotlin.test.Test
import kotlin.test.assertEquals

class DiscountTest {
    // region one
    @Test
    fun memberGetsTenPercent() = assertEquals(3_000, discount(30_000, member = true))
    // endregion
}
