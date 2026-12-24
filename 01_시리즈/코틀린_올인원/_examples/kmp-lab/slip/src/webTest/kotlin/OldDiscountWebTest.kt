import kotlin.test.Test
import kotlin.test.assertEquals

class OldDiscountWebTest {
    @Test
    fun roundsHalfUp() = assertEquals("683원", oldDiscountLabel(4_550, 0.15))
}
