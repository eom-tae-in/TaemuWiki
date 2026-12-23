package conc.coroutines

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.measureTime

class BlockOrSuspendTest {
    private fun run(block: (MutableList<String>) -> Unit): Pair<List<String>, Duration> {
        val log = mutableListOf<String>()
        val spent = measureTime { block(log) }
        return log to spent
    }

    @Test
    fun sleepingHoldsTheThread() {
        val (log, spent) = run { twoBlocking(it) }
        assertEquals(listOf("커피: 물 붓기", "커피: 컵에 따르기", "토스트: 빵 넣기", "토스트: 잼 바르기"), log)
        assertTrue(spent >= 290.milliseconds, "$spent")
    }

    @Test
    fun delayingLendsTheThread() {
        val (log, spent) = run { twoSuspending(it) }
        assertEquals(listOf("커피: 물 붓기", "토스트: 빵 넣기", "토스트: 잼 바르기", "커피: 컵에 따르기"), log)
        assertTrue(spent >= 190.milliseconds, "$spent")
    }
}

class BridgeTest {
    @Test
    fun runBlockingReturnsTheResult() = assertEquals("서울, 오늘은 20도", WeatherGreeter().greet("서울"))
}
