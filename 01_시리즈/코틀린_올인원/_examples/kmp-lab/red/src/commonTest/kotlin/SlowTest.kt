import kotlin.test.Test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext

// region slow
class SlowTest {
    @Test
    fun waitsForReal() = runTest {
        withContext(Dispatchers.Default) { delay(2_500) }
    }
}
// endregion
