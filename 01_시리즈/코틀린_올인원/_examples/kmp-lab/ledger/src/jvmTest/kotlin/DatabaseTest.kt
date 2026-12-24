import kotlin.test.Test
import kotlin.test.assertEquals

class DatabaseTest {
    @Test
    fun savesOneRowForEachDay() = assertEquals(2, saveToDatabase(mapOf("12-24" to 16_500, "12-25" to 3_800)))
}
