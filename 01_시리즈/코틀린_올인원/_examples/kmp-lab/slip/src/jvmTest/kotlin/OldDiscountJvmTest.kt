import kotlin.test.Test
import kotlin.test.assertEquals

class OldDiscountJvmTest {
    @Test
    fun roundsHalfToEven() = assertEquals("682원", oldDiscountLabel(4_550, 0.15))
}
