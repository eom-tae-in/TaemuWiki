package exercise.downloader

import exercise.downloader.Download.Cancelled
import exercise.downloader.Download.Done
import exercise.downloader.Download.Failed
import exercise.downloader.Download.Running
import exercise.downloader.Download.Waiting
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class DownloaderTest {
    /** 조각 하나에 100ms가 걸리는 서버. 몇 개를 겹쳐 받는지, 언제 불렸는지 적어 둔다 */
    private class FakeServer(
        private val clock: () -> Long,
        private val chunks: Int = 2,
        private val onChunk: suspend (file: String, call: Int) -> Unit = { _, _ -> },
    ) : FileServer {
        val calls = mutableListOf<Pair<Long, String>>()
        val stopped = mutableListOf<String>()
        var most = 0
        private var running = 0

        override suspend fun chunkCount(file: String): Int = chunks

        override suspend fun fetchChunk(file: String, index: Int): Int {
            calls += clock() to file
            most = maxOf(most, ++running)
            try {
                onChunk(file, calls.count { it.second == file })
                delay(100.milliseconds)
                return 500
            } catch (stop: CancellationException) {
                stopped += file
                throw stop
            } finally {
                running--
            }
        }
    }

    private fun TestScope.owner() = CoroutineScope(backgroundScope.coroutineContext + Job(backgroundScope.coroutineContext[Job]))

    @Test
    fun `1 - 조각을 받을 때마다 진행률이 바뀐다`() = runTest {
        val downloader = Downloader(owner(), FakeServer({ currentTime }, chunks = 4))
        val seen = mutableListOf<Download?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { downloader.downloads.collect { seen += it["바다"] } }
        downloader.start("바다")
        advanceTimeBy(1.seconds)
        assertEquals(listOf(null, Waiting, Running(0), Running(25), Running(50), Running(75), Done(2_000)), seen.dropRepeats() - Running(100))
    }

    @Test
    fun `1 - 시작한 순서대로 보인다`() = runTest {
        val downloader = Downloader(owner(), FakeServer({ currentTime }))
        listOf("다", "가", "나").forEach(downloader::start)
        assertEquals(listOf("다", "가", "나"), downloader.downloads.value.keys.toList())
    }

    @Test
    fun `2 - 한꺼번에 두 파일까지만 받는다`() = runTest {
        val server = FakeServer({ currentTime })
        val downloader = Downloader(owner(), server, limit = 2)
        listOf("가", "나", "다", "라", "마").forEach(downloader::start)
        advanceTimeBy(150.milliseconds)
        assertEquals(listOf(Running(50), Running(50), Waiting, Waiting, Waiting), downloader.downloads.value.values.toList())
        advanceTimeBy(451.milliseconds)
        assertEquals(List(5) { Done(1_000) }, downloader.downloads.value.values.toList())
        assertEquals(2, server.most)
    }

    @Test
    fun `2 - 받는 중에 또 누르면 한 번만 받는다`() = runTest {
        val server = FakeServer({ currentTime })
        val downloader = Downloader(owner(), server)
        repeat(3) { downloader.start("바다") }
        advanceTimeBy(150.milliseconds)
        downloader.start("바다")
        advanceTimeBy(1.seconds)
        assertEquals(2, server.calls.size)
    }

    @Test
    fun `3 - 끊기면 1초, 2초를 쉬고 다시 해 본다`() = runTest {
        val server = FakeServer({ currentTime }, chunks = 1) { _, call -> if (call <= 2) throw IOException("끊겼어요") }
        val downloader = Downloader(owner(), server)
        downloader.start("바다")
        advanceTimeBy(10.seconds)
        assertEquals(listOf(0L, 1_000L, 3_000L), server.calls.map { it.first })
        assertEquals(Done(500), downloader.downloads.value["바다"])
    }

    @Test
    fun `3 - 끝내 안 되면 까닭을 남기고 다른 파일은 계속 받는다`() = runTest {
        val scope = owner()
        val server = FakeServer({ currentTime }) { file, _ -> if (file == "고양이") throw IOException("끊겼어요") }
        val downloader = Downloader(scope, server)
        listOf("바다", "고양이", "노을").forEach(downloader::start)
        advanceTimeBy(10.seconds)
        assertEquals(mapOf("바다" to Done(1_000), "고양이" to Failed("끊겼어요"), "노을" to Done(1_000)), downloader.downloads.value)
        assertEquals(3, server.calls.count { it.second == "고양이" })
        assertTrue(scope.isActive, "파일 하나 때문에 화면의 스코프까지 멈췄어요")
    }

    @Test
    fun `3 - 다시 해 봐야 소용없는 실패는 바로 끝낸다`() = runTest {
        val scope = owner()
        val server = FakeServer({ currentTime }) { _, _ -> error("없는 파일이에요") }
        val downloader = Downloader(scope, server)
        downloader.start("바다")
        advanceTimeBy(10.seconds)
        assertEquals(Failed("없는 파일이에요"), downloader.downloads.value["바다"])
        assertEquals(1, server.calls.size)
        assertTrue(scope.isActive, "파일 하나 때문에 화면의 스코프까지 멈췄어요")
    }

    @Test
    fun `4 - 답이 없으면 기다리다가 다시 해 본다`() = runTest {
        val server = FakeServer({ currentTime }, chunks = 1) { _, call -> if (call == 1) awaitCancellation() }
        val downloader = Downloader(owner(), server, timeout = 3.seconds)
        downloader.start("바다")
        advanceTimeBy(10.seconds)
        assertEquals(listOf(0L, 4_000L), server.calls.map { it.first })
        assertEquals(Done(500), downloader.downloads.value["바다"])
    }

    @Test
    fun `4 - 끝내 답이 없으면 실패로 보인다`() = runTest {
        val server = FakeServer({ currentTime }) { _, _ -> awaitCancellation() }
        val downloader = Downloader(owner(), server, retries = 1, timeout = 3.seconds)
        downloader.start("바다")
        advanceTimeBy(10.seconds)
        assertEquals(Failed("3초 동안 답이 없어요"), downloader.downloads.value["바다"])
    }

    @Test
    fun `5 - 멈추면 서버에 묻던 것도 멈추고 빈자리를 넘긴다`() = runTest {
        val server = FakeServer({ currentTime })
        val downloader = Downloader(owner(), server, limit = 1)
        listOf("바다", "노을").forEach(downloader::start)
        advanceTimeBy(50.milliseconds)
        downloader.cancel("바다")
        runCurrent()
        assertEquals(mapOf("바다" to Cancelled, "노을" to Running(0)), downloader.downloads.value)
        assertEquals(listOf("바다"), server.stopped)
        advanceTimeBy(1.seconds)
        assertEquals(Done(1_000), downloader.downloads.value["노을"])
    }

    @Test
    fun `5 - 기다리던 것과 막 시작한 것도 멈춘다`() = runTest {
        val server = FakeServer({ currentTime })
        val downloader = Downloader(owner(), server, limit = 1)
        listOf("바다", "노을").forEach(downloader::start)
        advanceTimeBy(50.milliseconds)
        downloader.cancel("노을")
        downloader.start("숲")
        downloader.cancel("숲")
        advanceTimeBy(1.seconds)
        assertEquals(mapOf("바다" to Done(1_000), "노을" to Cancelled, "숲" to Cancelled), downloader.downloads.value)
        assertEquals(setOf("바다"), server.calls.map { it.second }.toSet())
    }

    @Test
    fun `5 - 멈춘 것이 실패로 번쩍이지 않는다`() = runTest {
        val downloader = Downloader(owner(), FakeServer({ currentTime }))
        val seen = mutableListOf<Download?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { downloader.downloads.collect { seen += it["바다"] } }
        downloader.start("바다")
        advanceTimeBy(50.milliseconds)
        downloader.cancel("바다")
        advanceTimeBy(1.seconds)
        assertEquals(listOf(null, Waiting, Running(0), Cancelled), seen.dropRepeats())
    }

    @Test
    fun `5 - 쉬는 중에 멈추면 다시 해 보지 않는다`() = runTest {
        val server = FakeServer({ currentTime }) { _, _ -> throw IOException("끊겼어요") }
        val downloader = Downloader(owner(), server)
        downloader.start("바다")
        advanceTimeBy(500.milliseconds)
        downloader.cancel("바다")
        advanceTimeBy(10.seconds)
        assertEquals(Cancelled, downloader.downloads.value["바다"])
        assertEquals(1, server.calls.size)
    }

    @Test
    fun `6 - 멈춘 것을 바로 다시 받을 수 있다`() = runTest {
        val downloader = Downloader(owner(), FakeServer({ currentTime }))
        downloader.start("바다")
        advanceTimeBy(150.milliseconds)
        downloader.cancel("바다")
        downloader.start("바다")
        runCurrent()
        assertEquals(Running(0), downloader.downloads.value["바다"])
        advanceTimeBy(1.seconds)
        assertEquals(Done(1_000), downloader.downloads.value["바다"])
    }

    @Test
    fun `6 - 기다리던 것을 멈췄다가 다시 누르면 기다리는 것으로 보인다`() = runTest {
        val downloader = Downloader(owner(), FakeServer({ currentTime }), limit = 1)
        listOf("바다", "노을").forEach(downloader::start)
        advanceTimeBy(50.milliseconds)
        downloader.cancel("노을")
        downloader.start("노을")
        runCurrent()
        assertEquals(Waiting, downloader.downloads.value["노을"])
    }

    @Test
    fun `6 - 화면이 닫히면 모두 멈춘다`() = runTest {
        val scope = owner()
        val server = FakeServer({ currentTime })
        val downloader = Downloader(scope, server, limit = 2)
        listOf("바다", "노을", "숲").forEach(downloader::start)
        advanceTimeBy(50.milliseconds)
        scope.cancel()
        runCurrent()
        assertEquals(setOf("바다", "노을"), server.stopped.toSet())
        assertEquals(2, server.calls.size)
        assertEquals(setOf<Download>(Cancelled), downloader.downloads.value.values.toSet())
    }

    private fun <T> List<T>.dropRepeats(): List<T> = filterIndexed { index, item -> index == 0 || this[index - 1] != item }
}
