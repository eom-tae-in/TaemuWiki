import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class OrderDeskTest {
    private class PaperBox : DraftBox {
        val papers = mutableListOf<String>()
        override fun save(text: String) { papers += text }
    }

    private val box = PaperBox()
    private val desk = OrderDesk(box)

    @Test
    fun keepsTheDraft() {
        assertEquals("적던 주문을 저장했어요", desk.pause("라떼 한 잔"))
        assertEquals(listOf("라떼 한 잔"), box.papers)
    }

    @Test
    fun givesDifferentNumbers() = assertNotEquals(desk.orderNumber(), desk.orderNumber())
}
