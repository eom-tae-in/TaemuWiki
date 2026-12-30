package conc.testing

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class TestingReviewTest {
    // region courier
    /** 정해 둔 답을 차례로 하는 배달원. "끊김"이면 연결이 끊긴다 */
    private class FakeCourier(vararg answers: String) {
        private val left = ArrayDeque(answers.toList())
        var asked = 0
            private set

        fun place(): String {
            asked++
            return left.removeFirst().also { if (it == "끊김") throw Offline() }
        }
    }

    private fun TestScope.trackerOf(courier: FakeCourier) =
        DeliveryTracker(StandardTestDispatcher(testScheduler), courier::place)
    // endregion

    // region tracker-test
    @Test
    fun tellsOnlyNewPlaces() = runTest {
        val courier = FakeCourier("가게", "가게", "다리", "도착")
        assertEquals(listOf("가게", "다리", "도착"), trackerOf(courier).places().toList())
        assertEquals(30_000, currentTime)
    }

    @Test
    fun survivesTwoBrokenConnections() = runTest {
        val courier = FakeCourier("끊김", "끊김", "도착")
        assertEquals(listOf("도착"), trackerOf(courier).places().toList())
        assertEquals(3_000, currentTime)   // 1초 + 2초
    }
    // endregion

    // region tracker-failure
    @Test
    fun failsAfterThreeBrokenConnections() = runTest {
        val seen = mutableListOf<String>()
        val courier = FakeCourier("가게", "끊김", "끊김", "끊김")
        assertFailsWith<Offline> { trackerOf(courier).places().toList(seen) }
        assertEquals(listOf("가게"), seen)
        assertEquals(13_000, currentTime)
    }

    @Test
    fun stopsAskingWhenNobodyListens() = runTest {
        val courier = FakeCourier("가게", "다리")
        assertEquals("가게", trackerOf(courier).places().first())
        advanceUntilIdle()
        assertEquals(1, courier.asked)
    }
    // endregion

    @Test
    fun quizClock() = runTest {
        launch { delay(1000.milliseconds); launch { delay(500.milliseconds) } }
        launch { delay(1200.milliseconds) }
        advanceUntilIdle()
        assertEquals(1500, currentTime)
    }

    @Test
    fun quizForgottenRun() = runTest {
        var saved = 0
        launch { saved++ }
        assertEquals(0, saved)
    }
}
