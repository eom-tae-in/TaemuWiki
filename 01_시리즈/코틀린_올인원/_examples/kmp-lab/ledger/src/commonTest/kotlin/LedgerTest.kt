import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class LedgerTest {
    // region test
    @Test
    fun addsUpEachDay() = runTest {
        val json = toJson(dailyTotals(sampleSales))
        assertEquals("""{"12-24":16500,"12-25":3800}""", json)
    }
    // endregion
}
