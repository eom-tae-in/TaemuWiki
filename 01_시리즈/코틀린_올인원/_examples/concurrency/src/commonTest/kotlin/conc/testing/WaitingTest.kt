package conc.testing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

@OptIn(ExperimentalCoroutinesApi::class)
class WaitingTest {
    // region retry-test
    @Test
    fun waitsLongerEachTime() = runTest {
        var tries = 0
        val answer = retrying(times = 4, firstWait = 1.seconds) {
            if (++tries < 4) throw Offline() else "주문 완료"
        }
        assertEquals("주문 완료", answer)
        assertEquals(7_000, currentTime)   // 1초 + 2초 + 4초
    }
    // endregion

    @Test
    fun givesUpWithTheLastFailure() = runTest {
        var tries = 0
        assertFailsWith<Offline> { retrying(times = 3, firstWait = 1.seconds) { tries++; throw Offline() } }
        assertEquals(3, tries)
        assertEquals(3_000, currentTime)
    }

    // region steps
    @Test
    fun movesTheClockByHand() = runTest {
        val log = mutableListOf<String>()
        launch {
            log += "출발"
            delay(10.minutes)
            log += "도착"
        }
        assertEquals(emptyList(), log)
        runCurrent()
        assertEquals(listOf("출발"), log)
        advanceTimeBy(10.minutes)
        assertEquals(listOf("출발"), log)
        runCurrent()
        assertEquals(listOf("출발", "도착"), log)
    }
    // endregion

    // region background
    @Test
    fun savesEveryThirtySeconds() = runTest {
        var saved = 0
        backgroundScope.saveEvery(30.seconds) { saved++ }
        advanceTimeBy(95.seconds)
        assertEquals(3, saved)
    }
    // endregion

    @Test
    fun idleIgnoresBackgroundWork() = runTest {
        var saved = 0
        backgroundScope.saveEvery(30.seconds) { saved++ }
        advanceUntilIdle()
        assertEquals(0L to 0, currentTime to saved)
        launch { delay(1.minutes) }
        advanceUntilIdle()
        assertEquals(60_000L to 1, currentTime to saved)
    }

    @Test
    fun jumpsFromEventToEvent() = runTest {
        val times = mutableListOf<Long>()
        launch { delay(1.hours); times += currentTime }
        launch { delay(5.seconds); times += currentTime; delay(1.minutes); times += currentTime }
        advanceUntilIdle()
        assertEquals(listOf(5_000L, 65_000L, 3_600_000L), times)
    }

    // region real-delay
    @Test
    fun otherDispatchersReallyWait() = runTest {
        val start = TimeSource.Monotonic.markNow()
        withContext(Dispatchers.Default) { delay(200.milliseconds) }
        assertTrue(start.elapsedNow() > 150.milliseconds)   // 타이머는 조금 일찍 울릴 수 있다
        assertEquals(0, currentTime)
    }
    // endregion
}
