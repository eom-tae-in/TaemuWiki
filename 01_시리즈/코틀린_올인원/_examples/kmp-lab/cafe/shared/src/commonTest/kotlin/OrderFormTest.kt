import kotlin.test.Test
import kotlin.test.assertEquals

class OrderFormTest {
    private val form = OrderForm("시험")

    @Test
    fun sendsOnlyGoodOrders() {
        assertEquals("[시험] 라떼 2잔을 보냈어요", form.submit(Order("라떼", 2)))
        assertEquals("한 번에 20잔까지예요", form.submit(Order("라떼", 30)))
    }
}
