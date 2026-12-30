import kotlin.test.Test
import kotlin.test.assertEquals

// region test
class RateLabelTest {
    @Test
    fun writesWholePercent() {
        assertEquals("10% 적립", rateLabel(0.1))
    }
}
// endregion
