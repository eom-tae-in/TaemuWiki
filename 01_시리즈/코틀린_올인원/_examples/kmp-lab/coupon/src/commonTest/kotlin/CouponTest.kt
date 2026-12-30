import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CouponTest {
    // region tests
    @Test
    fun dropsFractions() = assertEquals(682, couponDiscount(4_550, 15))

    @Test
    fun stopsAtTheLimit() = assertEquals(3_000, couponDiscount(48_000, 15))

    @Test
    fun refusesAStrangePercent() {
        assertFailsWith<IllegalArgumentException> {
            couponDiscount(1_000, 120)
        }
    }
    // endregion
}
