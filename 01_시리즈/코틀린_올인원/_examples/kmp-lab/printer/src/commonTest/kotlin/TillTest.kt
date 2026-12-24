import kotlin.test.Test
import kotlin.test.assertEquals

class TillTest {
    // region fake
    private class FakeBox : ReceiptBox {
        val saved = mutableListOf<String>()
        override fun save(line: String) { saved += line }
        override fun all(): List<String> = saved
    }

    @Test
    fun savesOneLineForEachSale() {
        val box = FakeBox()
        Till(box).sell("아메리카노", 4_500)
        assertEquals(listOf("아메리카노 · 4,500원"), box.saved)
    }
    // endregion
}
