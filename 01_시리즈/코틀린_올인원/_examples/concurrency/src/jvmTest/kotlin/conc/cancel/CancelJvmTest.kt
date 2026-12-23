package conc.cancel

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class CancelJvmTest {
    @Test
    fun blockingCodeDoesNotStop() = runBlocking {
        val blocked = blockedUntilDone()
        assertTrue(blocked > 300.milliseconds, "$blocked")
        val stopped = interrupted()
        assertTrue(stopped < 300.milliseconds, "$stopped")
        println("멈추는 데 걸린 시간: $blocked / $stopped")
    }

    @Test
    fun laterFailuresAreSuppressed() = runTest {
        assertEquals(listOf<String?>("날씨 연결 안 됨", "정리 실패"), firstFailureWins())
    }
}
