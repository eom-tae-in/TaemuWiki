package conc.testing

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class StreamsTest {
    // region search-test
    @Test
    fun searchesOnlyAfterAPause() = runTest {
        val asked = mutableListOf<String>()
        val typed = flow {
            emit("커"); delay(100.milliseconds)
            emit("커피"); delay(500.milliseconds)
            emit("커피콩"); delay(500.milliseconds)
        }
        val results = search(typed) { asked += it; "$it 결과" }.toList()
        assertEquals(listOf("커피", "커피콩"), asked)
        assertEquals(listOf("커피 결과", "커피콩 결과"), results)
    }
    // endregion

    // region latest-test
    @Test
    fun dropsTheAnswerThatCameTooLate() = runTest {
        val typed = flow { emit("커피"); delay(400.milliseconds); emit("홍차") }
        val results = search(typed) { delay(200.milliseconds); "$it 결과" }.toList()
        assertEquals(listOf("홍차 결과"), results)
    }
    // endregion

    @Test
    fun infiniteFlowsNeedAnEnd() = runTest {
        val ticks = flow { var tick = 0; while (true) { emit(tick++); delay(1000.milliseconds) } }
        assertEquals(listOf(0, 1, 2), ticks.take(3).toList())
        assertEquals(2000, currentTime)
        assertEquals(5, ticks.first { it == 5 })
    }

    // region record
    /** 지금부터 나오는 값을 모은다. 시험이 끝나면 저절로 멈춘다 */
    private fun <T> TestScope.record(source: Flow<T>): List<T> {
        val values = mutableListOf<T>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { source.toList(values) }
        return values
    }
    // endregion

    // region state-value
    @Test
    fun boardShowsAcceptedOrders() = runTest {
        val board = OrderBoard()
        board.accept("라떼")
        assertEquals(listOf("라떼"), board.orders.value)
    }
    // endregion

    // region bells-test
    @Test
    fun ringsForEachOrder() = runTest {
        val board = OrderBoard()
        val bells = record(board.bells)
        board.accept("라떼")
        board.accept("홍차")
        assertEquals(listOf("라떼 접수", "홍차 접수"), bells)
    }
    // endregion

    @Test
    fun lateSubscriberMissesTheBell() = runTest {
        val board = OrderBoard()
        board.accept("라떼")
        val bells = record(board.bells)
        board.accept("홍차")
        assertEquals(listOf("홍차 접수"), bells)
    }

    // region conflated
    @Test
    fun queuedCollectorSeesOnlyTheLastState() = runTest {
        val level = MutableStateFlow(0)
        val eager = record(level)
        val queued = mutableListOf<Int>()
        backgroundScope.launch { level.toList(queued) }
        runCurrent()
        level.value = 1
        level.value = 2
        runCurrent()
        assertEquals(listOf(0, 1, 2), eager)
        assertEquals(listOf(0, 2), queued)
    }
    // endregion

    // region oven-test
    @Test
    fun ovenNeedsAWatcher() = runTest {
        val oven = Oven(degrees = flowOf(180, 220), scope = backgroundScope)
        runCurrent()
        assertEquals(false, oven.isHot.value)
        val seen = record(oven.isHot)
        runCurrent()
        assertEquals(true, oven.isHot.value)
        assertEquals(listOf(false, true), seen)
    }
    // endregion

    // region failure-test
    @Test
    fun keepsValuesBeforeTheFailure() = runTest {
        val source = flow { emit("라떼"); throw Offline() }
        val seen = mutableListOf<String>()
        assertFailsWith<Offline> { source.toList(seen) }
        assertEquals(listOf("라떼"), seen)
    }
    // endregion

    @Test
    fun debounceWaitsUntilExactly300() = runTest {
        val seen = record(search(flow { emit("커피"); delay(1000.milliseconds) }) { it })
        advanceTimeBy(300.milliseconds)
        assertEquals(emptyList(), seen)
        runCurrent()
        assertEquals(listOf("커피"), seen)
    }
}
