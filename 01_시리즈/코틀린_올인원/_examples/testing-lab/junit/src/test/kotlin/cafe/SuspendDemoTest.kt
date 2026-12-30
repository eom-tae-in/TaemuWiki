package cafe

import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.measureTime

class SuspendDemoTest {
    // region suspend
    @org.junit.jupiter.api.Test
    suspend fun reallyWaits() {
        val took = measureTime { delay(200.milliseconds) }
        assertTrue(took >= 200.milliseconds)
    }

    @Test
    fun skipsTheWait() = runTest {
        delay(10.minutes)
        assertEquals(600_000, currentTime)
    }
    // endregion
}
