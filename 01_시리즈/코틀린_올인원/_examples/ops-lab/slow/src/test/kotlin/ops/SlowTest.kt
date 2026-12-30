package ops

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource

@OptIn(ExperimentalCoroutinesApi::class)
class SlowTest {
    // region average
    @Test
    fun averageHidesTheUnlucky() {
        val times =
            List(98) { 50.milliseconds } + List(2) { 2000.milliseconds }

        assertEquals(89.milliseconds, average(times))
        assertEquals(50.milliseconds, percentile(times, 50))
        assertEquals(2000.milliseconds, percentile(times, 99))
    }
    // endregion

    @Test
    fun waitingUsesAlmostNoCpu() {
        val cost = costOf(::askDatabase)
        assertTrue(cost.wall >= 100.milliseconds)
        assertTrue(cost.cpu < 50.milliseconds, "$cost")
    }

    // region queue
    @Test
    fun fiveTimesTheGuestsWaitInLine() = runTest {
        val quiet = Kitchen(burners = 4).serve(guests = 4, testTimeSource)
        val busy = Kitchen(burners = 4).serve(guests = 20, testTimeSource)

        assertEquals(50.milliseconds, percentile(quiet, 99))
        assertEquals(150.milliseconds, percentile(busy, 50))
        assertEquals(250.milliseconds, percentile(busy, 99))
    }
    // endregion

    @Test
    fun twoWaysToShortenTheLine() = runTest {
        val moreBurners = Kitchen(burners = 5).serve(guests = 20, testTimeSource)
        val shorterCooking = Kitchen(burners = 4, cooking = 25.milliseconds).serve(guests = 20, testTimeSource)

        assertEquals(200.milliseconds, percentile(moreBurners, 99))
        assertEquals(125.milliseconds, percentile(shorterCooking, 99))
    }

    // region trips
    @Test
    fun tenOrdersTakeOneTrip() = runTest {
        val menus = Menus()
        allAtOnce((1..10).toList(), menus)

        assertEquals(1, menus.trips)   // 시간이 아니라 횟수를 확인한다
    }
    // endregion

    @Test
    fun oneByOneMakesTenTrips() = runTest {
        val menus = Menus()
        assertEquals(allAtOnce((1..10).toList(), Menus()), oneByOne((1..10).toList(), menus))
        assertEquals(10, menus.trips)
        assertEquals(330, currentTime)
    }

    @Test
    fun smallPartsHardlyMatter() {
        assertEquals("1.10", "%.2f".format(overallSpeedup(share = 0.1, times = 10.0)))
        assertEquals("1.67", "%.2f".format(overallSpeedup(share = 0.8, times = 2.0)))
    }
}
