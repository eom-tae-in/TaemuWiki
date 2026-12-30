package exercise.cancel

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class CancelTest {
    @Test
    fun `1 - 처음 맞는 수를 찾는다`() = runTest {
        assertEquals(7, findFirst(1..10) { it % 7 == 0 })
        assertNull(findFirst(1..5) { it > 5 })
    }

    @Test
    fun `1 - 취소되면 다음 수로 가지 않는다`() = runTest {
        val seen = mutableListOf<Int>()
        val job = launch {
            val context = currentCoroutineContext()
            findFirst(1..100) { seen += it; if (it == 3) context.cancel(); false }
        }
        job.join()
        assertEquals(listOf(1, 2, 3), seen)
    }

    @Test
    fun `2 - 될 때까지 쉬었다 다시 한다`() = runTest {
        var tries = 0
        assertEquals("됨", retrying(3, 100.milliseconds) { if (++tries < 3) error("$tries") else "됨" })
        assertEquals(200L, currentTime)
    }

    @Test
    fun `2 - 마지막 예외를 던진다`() = runTest {
        var tries = 0
        val error = assertFailsWith<IllegalStateException> { retrying<Unit>(2, 100.milliseconds) { error("${++tries}번째") } }
        assertEquals("2번째", error.message)
        assertEquals(100L, currentTime)
    }

    @Test
    fun `2 - 취소되면 다시 하지 않는다`() = runTest {
        var tries = 0
        val job = launch { retrying(5, 0.milliseconds) { tries++; delay(1000) } }
        delay(10)
        job.cancel()
        job.join()
        assertEquals(1, tries)
    }

    private class SlowConnection(private val log: MutableList<String>, private val answerAfter: Long) : Connection {
        override suspend fun send(message: String): String {
            delay(answerAfter)
            if (message == "고장") throw SendFailed(message)
            return "$message 받음"
        }

        override suspend fun close() { delay(50); log += "닫음" }
    }

    @Test
    fun `3 - 무엇으로 끝나든 닫는다`() = runTest {
        val log = mutableListOf<String>()
        assertEquals("안녕 받음", askOnce({ SlowConnection(log, 10) }, "안녕", 100.milliseconds))
        assertEquals(listOf("닫음"), log)
        assertNull(askOnce({ SlowConnection(log, 1000) }, "안녕", 100.milliseconds))
        assertEquals(2, log.size)
        assertFailsWith<SendFailed> { askOnce({ SlowConnection(log, 10) }, "고장", 100.milliseconds) }
        assertEquals(3, log.size)
        val job = launch { askOnce({ SlowConnection(log, 1000) }, "안녕", 500.milliseconds) }
        delay(10)
        job.cancel()
        job.join()
        assertEquals(4, log.size)
    }

    @Test
    fun `4 - 실패한 주소만 모은다`() = runTest {
        val report = sendAll(listOf("가", "나", "다")) { delay(100); if (it == "나") throw SendFailed(it) }
        assertEquals(SendReport(sent = listOf("가", "다"), failed = listOf("나")), report)
        assertEquals(100L, currentTime)
    }

    @Test
    fun `4 - 다른 예외는 그대로 나온다`() = runTest {
        assertFailsWith<IllegalStateException> { sendAll(listOf("가", "나")) { if (it == "나") error("서버 주소 틀림") } }
    }

    @Test
    fun `5 - 실패해도 다음 일을 받는다`() = runTest {
        val log = mutableListOf<String>()
        val worker = Worker(StandardTestDispatcher(testScheduler)) { log += "알림: ${it.message}" }
        worker.submit { delay(10); error("고장") }
        worker.submit { delay(50); log += "옆의 일" }
        advanceTimeBy(100)
        worker.submit { log += "다음 일" }.join()
        assertEquals(listOf("알림: 고장", "옆의 일", "다음 일"), log)

        val long = worker.submit { delay(10_000); log += "긴 일" }
        advanceTimeBy(10)
        worker.close()
        long.join()
        worker.submit { log += "닫은 뒤" }
        advanceTimeBy(20_000)
        assertEquals(3, log.size)
    }
}
