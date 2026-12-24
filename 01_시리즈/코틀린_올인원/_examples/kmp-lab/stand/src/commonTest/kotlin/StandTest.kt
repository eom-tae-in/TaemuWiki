import kotlin.test.Test
import kotlin.test.assertEquals

class StandTest {
    // region test
    private class ListBox : ReceiptBox {
        private val lines = mutableListOf<String>()
        override fun save(line: String) { lines += line }
        override fun all(): List<String> = lines
    }

    @Test
    fun savesThePriceAfterTheCoupon() {
        val box = ListBox()
        val paid = Stand(box).sell("케이크 세트", 48_000, percent = 15)
        assertEquals(45_000, paid)
        assertEquals(listOf("케이크 세트 45,000원"), box.all())
    }
    // endregion
}
