import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking

class ClosingTest {
    @Test
    fun multipliesPriceByCount() = assertEquals(15_000, wonOf("라떼,5000,3"))

    @Test
    fun strangeLineIsNull() {
        assertNull(wonOf("봉투"))
        assertNull(wonOf("라떼,오천,1"))
    }

    @Test
    fun addsEveryCounter() = runBlocking {
        assertEquals(37_500, totalOf(listOf("sales/counter-1.csv", "sales/counter-2.csv")))
    }

    @Test
    fun missingFileIsAnException() {
        assertFailsWith<MissingFile> { runBlocking { totalOf(listOf("sales/none.csv")) } }
    }
}
