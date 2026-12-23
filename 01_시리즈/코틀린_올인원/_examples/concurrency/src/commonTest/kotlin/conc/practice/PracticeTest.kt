@file:OptIn(ExperimentalCoroutinesApi::class)

package conc.practice

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds

class PracticeTest {
    @Test
    fun ownerDecidesWhenItEnds() = runTest {
        val screen = CoroutineScope(StandardTestDispatcher(testScheduler) + Job())
        val board = MenuBoard(screen) { delay(100.milliseconds); listOf("라떼") }
        board.refresh()
        advanceUntilIdle()
        assertEquals(listOf("라떼"), board.menus.value)

        val closed = MenuBoard(screen) { delay(100.milliseconds); listOf("홍차") }
        closed.refresh()
        runCurrent()
        screen.cancel()
        advanceUntilIdle()
        assertEquals(emptyList(), closed.menus.value)
    }

    @Test
    fun watchingStops() = runTest {
        val level = MutableStateFlow(1)
        val shown = mutableListOf<Int>()
        val watching = level.watch(this) { shown += it }
        runCurrent()
        level.value = 2
        runCurrent()
        watching.stop()
        level.value = 3
        runCurrent()
        assertEquals(listOf(1, 2), shown)
    }

    @Test
    fun jobArgumentCutsTheTie() = runTest {
        val loose = mutableListOf<String>()
        cutLoose(loose)
        assertEquals(listOf("화면 닫기"), loose)
        val inside = mutableListOf<String>()
        stayInside(inside)
        assertEquals(listOf("저장 끝", "화면 닫기"), inside)
    }

    @Test
    fun awaitRightAwayIsSequential() = runTest {
        assertEquals("4500원, 7잔", oneByOne())
        assertEquals(200, currentTime)
        assertEquals("4500원, 7잔", together())
        assertEquals(300, currentTime)
    }

    @Test
    fun joinDoesNotTellFailure() = runTest {
        val log = mutableListOf<String>()
        silentFailure(log)
        assertEquals(listOf("저장했어요"), log)
    }

    @Test
    fun globalIgnoresTheScreen() = runTest {
        val log = mutableListOf<String>()
        val job = Receipts(log).printForever("라떼")
        assertEquals(null, job.parent)
        job.join()
        assertEquals(listOf("라떼 영수증"), log)
        assertEquals(0, currentTime)   // 진짜 시계로 기다렸다
    }
}
