import kotlin.test.Test
import kotlin.test.assertEquals

class PlatformTest {
    // region contract
    @Test
    fun writesWonTheSameWayEverywhere() {
        assertEquals("0원", won(0))
        assertEquals("4,500원", won(4_500))
        assertEquals("1,234,567원", won(1_234_567))
    }

    @Test
    fun keepsLinesInOrder() {
        val box = openReceiptBox()
        box.save("첫째")
        box.save("둘째")
        assertEquals(listOf("첫째", "둘째"), box.all())
    }
    // endregion

    @Test
    fun countsUp() {
        val counter = Counter()
        assertEquals(listOf(1, 2, 3), List(3) { counter.next() })
    }
}
