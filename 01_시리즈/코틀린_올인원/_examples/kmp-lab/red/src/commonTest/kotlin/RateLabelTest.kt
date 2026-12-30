import kotlin.test.Test
import kotlin.test.assertEquals

// region test
class RateLabelTest {
    @Test
    fun writesPercent() {
        assertEquals("10.0% 적립", rateLabel(0.1))
    }
}
// endregion
