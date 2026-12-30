import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

// region test
class SyncTest {
    @Test
    fun triesUntilItWorks() = runTest {
        var left = 2
        assertEquals(3, sendWithRetry { left-- == 0 })
    }
}
// endregion
