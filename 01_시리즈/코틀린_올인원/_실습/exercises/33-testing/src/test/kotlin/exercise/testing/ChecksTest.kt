@file:OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)

package exercise.testing

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class ChecksTest {
    private fun catches(name: String, check: suspend TestScope.() -> Unit) {
        assertFailsWith<AssertionError>("이 버그를 놓쳤어요: $name") { runTest(timeout = 5.seconds) { check() } }
    }

    private fun retry(times: Int = 3, waits: List<Duration> = listOf(1.seconds, 2.seconds)) = Retry { action ->
        var failures = 0
        while (true) {
            try {
                return@Retry action()
            } catch (failure: Offline) {
                if (++failures == times) throw failure
                delay(waits.getOrElse(failures - 1) { waits.last() })
            }
        }
        @Suppress("UNREACHABLE_CODE")
        error("여기까지 오지 않아요")
    }

    private fun autoSave(first: Duration = 30.seconds, period: Duration = 30.seconds) = AutoSave { scope, save ->
        scope.launch {
            delay(first)
            while (true) { save(); delay(period) }
        }
    }

    private fun search(quiet: Duration = 300.milliseconds) = Search { typed, find ->
        typed.debounce(quiet).distinctUntilChanged().map(find)
    }

    @Test
    fun `1 - 맞는 재시도는 통과한다`() = runTest { checkRetry(retry()) }

    @Test
    fun `1 - 틀린 재시도를 잡는다`() {
        catches("쉬는 시간이 늘어나지 않아요") { checkRetry(retry(waits = listOf(1.seconds))) }
        catches("쉬지 않아요") { checkRetry(retry(waits = listOf(Duration.ZERO))) }
        catches("네 번 불러요") { checkRetry(retry(times = 4)) }
        catches("처음에 2초를 쉬어요") { checkRetry(retry(waits = listOf(2.seconds, 1.seconds))) }
        catches("실패를 삼켜요") {
            checkRetry { action -> try { retry().run(action) } catch (_: Offline) { "실패" } }
        }
    }

    @Test
    fun `2 - 맞는 자동 저장은 통과한다`() = runTest(timeout = 5.seconds) { checkAutoSave(autoSave()) }

    @Test
    fun `2 - 틀린 자동 저장을 잡는다`() {
        catches("켜자마자 저장해요") { checkAutoSave(autoSave(first = Duration.ZERO)) }
        catches("31초마다 저장해요") { checkAutoSave(autoSave(period = 31.seconds)) }
        catches("29초마다 저장해요") { checkAutoSave(autoSave(first = 29.seconds, period = 29.seconds)) }
        catches("한 번만 저장해요") { checkAutoSave { scope, save -> scope.launch { delay(30.seconds); save() } } }
    }

    @Test
    fun `3 - 영수증이 가상 시간으로 나온다`() = runTest {
        assertEquals("라떼 영수증", receiptForTest().print("라떼"))
        assertEquals(3_000, currentTime)
    }

    @Test
    fun `4 - 지금부터 나오는 값을 바로 모은다`() = runTest(timeout = 5.seconds) {
        val bells = MutableSharedFlow<String>()
        val level = MutableStateFlow(0)
        bells.emit("놓친 알림")
        val heard = record(bells)
        val levels = record(level)
        bells.emit("라떼 접수")
        level.value = 1
        level.value = 2
        assertEquals(listOf("라떼 접수"), heard)
        assertEquals(listOf(0, 1, 2), levels)
    }

    @Test
    fun `5 - 맞는 검색은 통과한다`() = runTest { checkSearch(search()) }

    @Test
    fun `5 - 틀린 검색을 잡는다`() {
        catches("칠 때마다 찾아요") { checkSearch { typed, find -> typed.map(find) } }
        catches("200ms만 기다려요") { checkSearch(search(quiet = 200.milliseconds)) }
        catches("500ms나 기다려요") { checkSearch(search(quiet = 500.milliseconds)) }
        catches("같은 말을 다시 찾아요") { checkSearch { typed, find -> typed.debounce(300.milliseconds).map(find) } }
    }
}
