import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OrderTest {
    @Test
    fun findsProblems() {
        assertEquals("메뉴를 골라 주세요", Order(" ", 1).problem())
        assertEquals("한 번에 20잔까지예요", Order("라떼", 21).problem())
        assertNull(Order("라떼", 20).problem())
    }
}
