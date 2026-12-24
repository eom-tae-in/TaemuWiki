package study.ch11

import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertEquals
import kotlin.time.Duration.Companion.minutes
import kotlin.time.measureTime

@OptIn(ExperimentalCoroutinesApi::class)
class VirtualTimeTest {
    // #region virtual
    @Test
    fun `10분 뒤의 안내를 기다리지 않고 확인한다`() = runTest {
        val sent = mutableListOf<String>()
        val waiting = StandardTestDispatcher(testScheduler)     // 가상 시계를 함께 쓰는 디스패처
        launch { ReturnReminder(waiting, sent::add).remind("R1") }

        advanceTimeBy(10.minutes); assertEquals(0, sent.size)   // 정각의 일은 아직 하지 않아요
        runCurrent();              assertEquals(listOf("R1 반납 시간이에요"), sent)
    }
    // #endregion

    // #region measure
    @Test
    fun `가상 시간이 닿는 곳과 닿지 않는 곳`() = runTest {
        report("delay(10분)") { delay(10.minutes) }
        report("Dispatchers.Default에서 delay(300)") { withContext(Dispatchers.Default) { delay(300) } }
        report("Thread.sleep(300)") { Thread.sleep(300) }
        val before = System.currentTimeMillis()
        delay(10.minutes)
        println("delay(10분) 동안 시스템 시계는 ${(System.currentTimeMillis() - before) / 1000}초 갔어요")
    }
    // #endregion

    private suspend fun TestScope.report(name: String, work: suspend () -> Unit) {
        val virtual = currentTime
        val real = measureTime { work() }
        println("%s: 가상 %,d ms, 실제 %s".format(name, currentTime - virtual, if (real.inWholeMilliseconds < 100) "0.1초 미만" else "%.1f초".format(real.inWholeMilliseconds / 1000.0)))
    }
}
