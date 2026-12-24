package kiosk

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

class WaitingTest {
    @Test
    fun promiseBecomesValueOrException() = runTest {
        assertEquals("라떼 3개 남음", stockText("라떼"))
        assertEquals("쿠키 확인 실패", stockText("쿠키"))
    }

    @Test
    fun coroutineBecomesPromise() = runTest {
        var got = ""
        val _ = stockPromise("라떼").then { got = it }
        withContext(Dispatchers.Default) { delay(50) }
        assertEquals("라떼 3개 남음", got)
    }

    @Test
    fun oneThreadStillHasGaps() = runTest {
        val careless = Shelf(cakes = 1)
        assertEquals(listOf(true, true), List(2) { async { careless.sellCarelessly() } }.awaitAll())
        assertEquals(-1, careless.cakes)

        val careful = Shelf(cakes = 1)
        assertEquals(listOf(true, false), List(2) { async { careful.sell() } }.awaitAll())
        assertEquals(0, careful.cakes)
    }

    @Test
    fun changingDispatcherDoesNotFreeTheThread() = runTest {
        withContext(Dispatchers.Default) {
            val asked = performance.now()
            var late = 0.0
            val timer = launch { delay(10); late = performance.now() - asked }
            withContext(Dispatchers.Default) { busyFor(100) }
            timer.join()
            assertTrue(late >= 100.0, "$late")
        }
    }

    @Test
    fun slicesGiveTheSameSum() = runTest {
        assertEquals(50_000, sumInSlices(IntArray(50_000) { 1 }))
    }

    @Test
    fun yieldDoesNotLetTheTimerIn() = runTest {
        assertTrue(waitedWith { yield() } >= 100.0)
        assertTrue(waitedWith { delay(1) } < 60.0)
    }

    @Test
    fun cancellingClearsTheTimer() = runTest {
        withContext(Dispatchers.Default) {
            var cleared = false
            val waiting = launch { bell(1_000) { cleared = true } }
            delay(5)
            waiting.cancelAndJoin()
            assertTrue(cleared)
        }
    }
}
