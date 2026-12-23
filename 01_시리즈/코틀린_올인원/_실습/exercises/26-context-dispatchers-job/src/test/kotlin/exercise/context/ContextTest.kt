package exercise.context

import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

@OptIn(ExperimentalCoroutinesApi::class)
class ContextTest {
    @Test
    fun `1 - 요청 번호를 꺼낸다`() = runTest {
        assertEquals("[요청 없음] 저장", tagged("저장"))
        withContext(RequestId("r-7")) {
            assertEquals("[r-7] 저장", tagged("저장"))
            assertEquals("[r-7] 자식", async { tagged("자식") }.await())
        }
    }

    @Test
    fun `2 - 일마다 디스패처를 옮긴다`() = runTest {
        val reading = StandardTestDispatcher(testScheduler)
        val decoding = StandardTestDispatcher(testScheduler)
        suspend fun here() = currentCoroutineContext()[ContinuationInterceptor]
        val before = here()
        val result = PhotoLoader(reading, decoding).load(
            "산",
            read = { assertSame(reading, here()); "$it 원본" },
            decode = { assertSame(decoding, here()); "$it 그림" },
        )
        assertEquals("산 원본 그림", result)
        assertSame(before, here())
    }

    @Test
    fun `3 - 상태를 낱말로`() = runTest {
        val normal = launch(start = CoroutineStart.LAZY) { launch { delay(100) } }
        assertEquals("시작 전", normal.word())
        normal.start()
        runCurrent()
        assertEquals("진행 중", normal.word())
        normal.join()
        assertEquals("완료", normal.word())

        val stopped = launch {
            try { delay(1000) } finally { withContext(NonCancellable) { delay(50) } }
        }
        runCurrent()
        stopped.cancel()
        assertEquals("멈추는 중", stopped.word())
        stopped.join()
        assertEquals("멈춤", stopped.word())
    }

    @Test
    fun `4 - 정리가 끝난 뒤에 시작한다`() = runTest {
        val log = mutableListOf<String>()
        val old = launch {
            try { delay(1000) } finally { withContext(NonCancellable) { delay(50); log += "앞의 일 정리" } }
        }
        runCurrent()
        replaceJob(old) { launch { log += "새 일" } }.join()
        assertEquals(listOf("앞의 일 정리", "새 일"), log)
        replaceJob(null) { launch { log += "처음" } }.join()
        assertEquals("처음", log.last())
    }

    @Test
    fun `5 - 멈춰도 다시 더할 수 있다`() = runTest {
        val log = mutableListOf<String>()
        TaskBoard(StandardTestDispatcher(testScheduler)).use { board ->
            suspend fun work(time: Long) { delay(time); log += currentCoroutineContext()[CoroutineName]?.name.orEmpty() }
            board.add("짧은 일") { work(100) }
            board.add("긴 일") { work(1000) }
            assertEquals(2, board.running)
            advanceTimeBy(101)
            assertEquals(1, board.running)
            board.stopAll()
            runCurrent()
            assertEquals(0, board.running)
            board.add("다시 더한 일") { work(100) }
            advanceTimeBy(2000)
            assertEquals(listOf("짧은 일", "다시 더한 일"), log)
            board.close()
            board.add("닫은 뒤") { work(1) }
            advanceTimeBy(2000)
            assertEquals(2, log.size)
        }
    }

    @Test
    fun `5 - 실패는 옆으로 번지지 않는다`() = runTest {
        val log = mutableListOf<String>()
        val handler = CoroutineExceptionHandler { _, error -> log += "실패: ${error.message}" }
        TaskBoard(StandardTestDispatcher(testScheduler) + handler).use { board ->
            board.add("나쁜 일") { delay(10); error("고장") }
            board.add("좋은 일") { delay(100); log += "좋은 일 끝" }
            advanceTimeBy(200)
        }
        assertEquals(listOf("실패: 고장", "좋은 일 끝"), log)
    }
}
