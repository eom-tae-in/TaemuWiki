package conc.coroutines

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CoroutineBasicsTest {
    private suspend fun <T> TestScope.timed(block: suspend () -> T): Pair<T, Long> {
        val before = currentTime
        val result = block()
        return result to currentTime - before
    }

    @Test
    fun suspendingCallsRunInOrder() = runTest {
        assertEquals("서울 20도, 제주도 30도" to 200L, timed { report(listOf("서울", "제주도")) })
        assertEquals("서울 20도, 제주도 30도" to 200L, timed { reportShort(listOf("서울", "제주도")) })
        assertEquals(0, withFallback(0) { error("고장") })
        assertEquals(20, withFallback(0) { temperature("서울") })
        assertEquals("값", MemoryStorage(mapOf("열쇠" to "값")).load("열쇠"))
        assertEquals(9L to 0L, timed { busyWork(9).toLong() })
    }

    @Test
    fun launchedBodyRunsLater() = runTest {
        assertEquals(listOf("launch 다음 줄", "코루틴 시작", "코루틴 끝", "join 다음 줄"), launchOrder())
        assertEquals(50 to 100L, timed { total() })
        assertEquals(
            listOf("바로 시작", "본문", "보통", "바로 시작한 쪽의 나머지", "미룬 것"),
            startOrders(),
        )
        assertEquals(listOf("블록의 마지막 줄", "자식 끝", "coroutineScope 다음 줄"), scopeWaits())
    }

    @Test
    fun scopeEndsWithItsOwner() = runTest {
        val log = mutableListOf<String>()
        val screen = ClockScreen(StandardTestDispatcher(testScheduler), log)
        screen.open()
        advanceTimeBy(2500)
        screen.close()
        advanceTimeBy(5000)
        assertEquals(listOf("1 초", "2 초", "화면 닫힘"), log)
    }

    @Test
    fun leakedCoroutineKeepsTicking() = runTest {
        val log = mutableListOf<String>()
        val nobodyCancels = CoroutineScope(StandardTestDispatcher(testScheduler))
        val screen = LeakyClock(nobodyCancels, log)
        screen.open()
        advanceTimeBy(1500)
        screen.close()
        advanceTimeBy(2000)
        runCurrent()
        nobodyCancels.cancel()
        assertEquals(listOf("째깍", "화면 닫힘", "째깍", "째깍"), log)
        assertTrue(globalScopeHasNoJob())
    }

    @Test
    fun suspendWaitsAndExtensionReturns() = runTest {
        assertEquals(
            listOf("새로 고침 끝", "refresh 다음 줄", "refreshInBackground 다음 줄", "새로 고침 끝"),
            compareShapes(this),
        )
    }

    @Test
    fun parentWaitsForChildren() = runTest {
        val expected = listOf("여행: 본문 끝", "숙소: 본문 끝", "사진: 내려받음", "항공권: 예약", "계획 완성")
        assertEquals(expected to 300L, timed { tripReport(mutableListOf(), ::planTrip) })
    }

    @Test
    fun oneFailureStopsTheFamily() = runTest {
        val expected = listOf("여행: 본문 끝", "항공권: 매진", "다시 고르기: 항공권이 없어요")
        assertEquals(expected to 100L, timed { tripReport(mutableListOf(), ::planTripSoldOut) })
    }

    @Test
    fun compositionDecidesTheTime() = runTest {
        val answer = "서울 맑음, 먼지 적음"
        assertEquals(answer to 350L, timed { widgetInOrder() })
        assertEquals(answer to 250L, timed { widgetTogether() })
        assertEquals(answer to 350L, timed { widgetByMistake() })
        assertEquals(listOf("서울 맑음", "부산 맑음") to 100L, timed { allCities(listOf("서울", "부산")) })
        assertEquals(answer to 300L, timed { lazyWithoutStart() })
        assertEquals("집에 있을래요" to 0L, timed { onlyIfNeeded(outdoors = false) })
        assertEquals("먼지 적음" to 200L, timed { onlyIfNeeded(outdoors = true) })
    }
}
