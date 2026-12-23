package exercise.practice

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import reactor.core.publisher.Flux
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class PracticeTest {
    @Test
    fun `1 - 한꺼번에 세 번까지만 묻고 부른 스레드는 막지 않는다`() = runBlocking<Unit> {
        val caller = Thread.currentThread()
        val running = AtomicInteger()
        val most = AtomicInteger()
        val calledOnCaller = AtomicBoolean()
        val storage = Storage { menu ->
            if (Thread.currentThread() === caller) calledOnCaller.set(true)
            most.accumulateAndGet(running.incrementAndGet(), ::maxOf)
            Thread.sleep(30)
            running.decrementAndGet()
            menu.length
        }
        assertEquals(List(12) { 2 }, List(12) { async { storage.count("라떼") } }.awaitAll())
        assertEquals(false, calledOnCaller.get(), "부른 스레드에서 막혔어요")
        assertEquals(3, most.get(), "한꺼번에 물은 횟수의 최댓값")
    }

    @Test
    fun `2 - 싼 가격을 찾으면 구독을 끊는다`() = runBlocking<Unit> {
        val cancelled = AtomicBoolean()
        val prices = Flux.just(6_000, 4_500).concatWith(Flux.never()).doOnCancel { cancelled.set(true) }
        assertEquals(4_500, withTimeoutOrNull(1.seconds) { firstCheap(prices, limit = 5_000) })
        assertTrue(cancelled.get(), "구독이 남아 있어요")
        assertEquals(null, firstCheap(Flux.just(6_000), limit = 5_000))
        assertEquals(null, firstCheap(Flux.empty(), limit = 5_000))
    }

    @Test
    fun `3 - 스코프가 취소되면 올리던 사진도 멈춘다`() = runBlocking<Unit> {
        val screen = CoroutineScope(Dispatchers.Default + Job())
        val started = CompletableDeferred<Unit>()
        val stopped = CompletableDeferred<Unit>()
        PhotoUploader(screen) {
            started.complete(Unit)
            try { awaitCancellation() } finally { stopped.complete(Unit) }
        }.start("바다")
        withTimeout(1.seconds) { started.await() }
        screen.cancel()
        assertNotNull(withTimeoutOrNull(1.seconds) { stopped.await() }, "화면이 닫혔는데 계속 올리고 있어요")
    }

    @Test
    fun `4 - 둘을 겹쳐서 부른다`() = runBlocking<Unit> {
        val userAsked = CompletableDeferred<Unit>()
        val newsAsked = CompletableDeferred<Unit>()
        val page = withTimeoutOrNull(1.seconds) {
            page(
                user = { userAsked.complete(Unit); newsAsked.await(); "민지" },
                news = { newsAsked.complete(Unit); userAsked.await(); "새 메뉴" },
            )
        }
        assertEquals("민지: 새 메뉴", page)
    }

    @Test
    fun `4 - 하나가 실패하면 다른 하나도 멈춘다`() = runBlocking<Unit> {
        val newsAsked = CompletableDeferred<Unit>()
        val newsStopped = CompletableDeferred<Unit>()
        assertFailsWith<IllegalStateException> {
            withTimeout(1.seconds) {
                page(
                    user = { newsAsked.await(); error("로그인이 풀렸어요") },
                    news = { newsAsked.complete(Unit); try { awaitCancellation() } finally { newsStopped.complete(Unit) } },
                )
            }
        }.also { assertTrue(it !is CancellationException, "실패 대신 시간 초과가 났어요") }
        assertNotNull(withTimeoutOrNull(1.seconds) { newsStopped.await() }, "소식을 계속 기다리고 있어요")
    }

    @Test
    fun `5 - 스레드가 하나여도 멈추지 않는다`() {
        val thread = Executors.newSingleThreadExecutor { Thread(it).apply { isDaemon = true } }
        val worker = thread.asCoroutineDispatcher()
        val theme = Theme(worker) { "어두운 화면" }
        val answer = CompletableFuture<String>()
        Thread { answer.complete(runBlocking { withContext(worker) { theme.current() } }) }.apply { isDaemon = true }.start()
        assertEquals("어두운 화면", answer.completeOnTimeout("멈췄어요", 1, TimeUnit.SECONDS).get())
        thread.shutdownNow()
    }
}
