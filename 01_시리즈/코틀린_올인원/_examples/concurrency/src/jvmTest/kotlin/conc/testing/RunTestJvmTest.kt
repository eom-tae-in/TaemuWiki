package conc.testing

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

class RunTestJvmTest {
    @Test
    fun aYearPassesQuickly() {
        val real = measureTime { runTest { delay(365.days) } }
        println("365일을 기다린 실제 시간: $real")
        assertTrue(real < 5.seconds)
    }

    // region failures
    @Test
    fun childFailureFailsTheTest() {
        assertFailsWith<Offline> { runTest { launch { throw Offline() } } }
        assertFailsWith<Offline> { runTest { CoroutineScope(Job()).launch { throw Offline() }.join() } }
    }
    // endregion

    // region hanging
    @Test
    fun hangingTestFails() {
        val failure = assertFailsWith<AssertionError> {
            runTest(timeout = 100.milliseconds) { CompletableDeferred<Unit>().await() }
        }
        println("시간이 다 되면: ${failure.message}")
    }

    @Test
    fun uselessLoopKeepsRunTestWaiting() {
        val failure = assertFailsWith<AssertionError> {
            runTest(timeout = 100.milliseconds) { saveEvery(30.seconds) { } }
        }
        println("끝나지 않는 자식: ${failure.message}")
    }
    // endregion

    @Test
    fun hardWiredTakesRealTime() {
        val hard = measureTime { runTest { HardWiredReport().make() } }
        println("박아 둔 디스패처: $hard")
        assertTrue(hard >= 200.milliseconds)
        assertEquals(Dispatchers.Default, Dispatchers.Default)
    }
}
