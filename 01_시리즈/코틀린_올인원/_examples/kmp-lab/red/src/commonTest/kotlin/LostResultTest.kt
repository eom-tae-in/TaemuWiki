import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest

// region lost
class LostResultTest {
    @Test
    fun wrongButGreen() {
        runTest {
            delay(10)
            assertEquals(5, 2 + 2)
        }
    }
}
// endregion
