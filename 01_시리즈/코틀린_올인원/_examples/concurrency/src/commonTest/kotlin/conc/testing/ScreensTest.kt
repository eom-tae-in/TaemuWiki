package conc.testing

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class ScreensTest {
    @Test
    fun hardWiredReportReallyWaits() = runTest {
        assertEquals("커피 12잔", HardWiredReport().make())
        assertEquals(0, currentTime)
    }

    // region injected-test
    @Test
    fun reportTakesVirtualTime() = runTest {
        val report = Report(StandardTestDispatcher(testScheduler))
        assertEquals("커피 12잔", report.make())
        assertEquals(200, currentTime)
    }
    // endregion

    // region order
    private fun TestScope.orderOn(dispatcher: TestDispatcher): List<String> {
        val log = mutableListOf<String>()
        launch(dispatcher) {
            log += "자식 시작"
            delay(1.seconds)
            log += "자식 끝"
        }
        log += "본문"
        advanceUntilIdle()
        return log
    }
    // endregion

    // region order-test
    @Test
    fun standardQueuesAndUnconfinedEnters() = runTest {
        assertEquals(listOf("본문", "자식 시작", "자식 끝"), orderOn(StandardTestDispatcher(testScheduler)))
        assertEquals(listOf("자식 시작", "본문", "자식 끝"), orderOn(UnconfinedTestDispatcher(testScheduler)))
    }
    // endregion

    @Test
    fun nestedUnconfinedLaunchWaits() = runTest(UnconfinedTestDispatcher()) {
        val log = mutableListOf<String>()
        launch {
            log += "바깥 시작"
            launch { log += "안쪽" }
            log += "바깥 끝"
        }
        assertEquals(listOf("바깥 시작", "바깥 끝", "안쪽"), log)
    }

    // region two-clocks
    @Test
    fun twoClocksAreNotAllowed() = runTest {
        val failure = assertFailsWith<IllegalStateException> {
            withContext(StandardTestDispatcher()) { delay(1.seconds) }
        }
        assertContains(failure.message!!, "Detected use of different schedulers")
    }
    // endregion
}

// region screen-test
@OptIn(ExperimentalCoroutinesApi::class)
class MenuScreenTest {
    @BeforeTest
    fun replaceMain() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun restoreMain() = Dispatchers.resetMain()

    @Test
    fun showsMenuWhenItArrives() = runTest {
        val screen = MenuScreen { delay(500.milliseconds); "아메리카노" }
        screen.open()
        assertEquals("불러오는 중", screen.text)
        advanceUntilIdle()
        assertEquals("아메리카노", screen.text)
        assertEquals(500, currentTime)
    }
    // endregion

    @Test
    fun closedScreenIgnoresTheAnswer() = runTest {
        val answer = CompletableDeferred<String>()
        val screen = MenuScreen { answer.await() }
        screen.open()
        testScheduler.runCurrent()
        screen.close()
        answer.complete("아메리카노")
        advanceUntilIdle()
        assertEquals("불러오는 중", screen.text)
    }
}
