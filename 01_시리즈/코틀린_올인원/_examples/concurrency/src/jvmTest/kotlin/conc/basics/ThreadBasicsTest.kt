package conc.basics

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ThreadBasicsTest {
    @Test
    fun threadsHaveNamesStacksAndSharedHeap() {
        assertEquals(listOf("주방: 요리", "손님에게 전달"), whoCooks())
        assertEquals(listOf(3, 5), separateStacks())
        assertEquals((0..<20).toList(), arrivalOrder(20).sorted())
        assertEquals(listOf("주방: 불이 났어요", "손님은 몰라요"), accidentInKitchen())
        assertContains(aboutThisProcess(), "프로세스")
    }

    @Test
    fun poolRunsEverything() {
        assertEquals(listOf(4, 8, 25), runAll(2, listOf(10, 20, 100).map { limit -> { countPrimes(limit) } }))
        assertEquals(List(4) { "답" }, runAll(4, List(4) { ::askServer }))
    }

    @Test
    fun fourWaysToWait() {
        assertEquals(Thread.State.WAITING, stateWhileWaiting())
        fun bakery() = Bakery().apply { startBaking("식빵", 50) }
        assertEquals(listOf("식빵 받음", "집으로"), syncBlocking(bakery()))
        assertEquals(listOf("아직이래서 책 읽기", "식빵 받음"), syncNonBlocking(bakery()))
        val called = asyncNonBlocking(bakery())
        assertFalse(called.isDone)
        assertEquals(listOf("식빵 받음"), called.get(5, TimeUnit.SECONDS))
        assertEquals(listOf("식빵 받음"), asyncBlocking(bakery()))
    }

    @Test
    fun futuresFlatten() {
        assertEquals("빵 7: 3000원", firstOrderPrice(FutureShop(), "다온").get())
        assertEquals("모르는 손님", firstOrderPrice(FutureShop(), "가람").get())
    }

    @Test
    fun sharedStateNeedsRules() {
        assertTrue(countWithThreads(4, 10_000) in 1..40_000)
        assertEquals(9, forcedLostUpdate())
        assertEquals(40_000, countSeparately(4, 10_000))
        val locked = LockedCounter()
        val atomic = AtomicCounter()
        List(4) { thread { repeat(10_000) { locked.increment(); atomic.increment() } } }.forEach { it.join() }
        assertEquals(40_000, locked.value)
        assertEquals(40_000, atomic.value)
    }

    @Test
    fun sellingExactlyOnce() {
        val office = TicketOffice(100)
        val sold = java.util.concurrent.atomic.AtomicInteger()
        List(4) { thread { repeat(1_000) { if (office.sell()) sold.incrementAndGet() } } }.forEach { it.join() }
        assertEquals(100, sold.get())
        assertTrue(TicketOffice(1).sellUnsafely())
    }

    @Test
    fun volatileFlagStopsWorker() {
        val worker = Worker()
        val running = worker.start()
        worker.stop()
        running.join(5_000)
        assertFalse(running.isAlive)
    }

    @Test
    fun oppositeOrderGetsStuck() {
        val mine = Account(1_000)
        val yours = Account(1_000)
        val holding = CountDownLatch(2)
        val results = java.util.concurrent.ConcurrentLinkedQueue<Boolean>()
        val threads = listOf(
            thread { results += transferCarelessly(mine, yours, 100, holding) },
            thread { results += transferCarelessly(yours, mine, 200, holding) },
        )
        threads.forEach { it.join() }
        assertTrue(false in results)
    }

    @Test
    fun sameOrderNeverGetsStuck() {
        val mine = NumberedAccount(1, 100_000)
        val yours = NumberedAccount(2, 100_000)
        listOf(
            thread { repeat(1_000) { transfer(mine, yours, 1) } },
            thread { repeat(1_000) { transfer(yours, mine, 2) } },
        ).forEach { it.join() }
        assertEquals(101_000, mine.money)
        assertEquals(99_000, yours.money)
    }

    @Test
    fun poolsReuseQueueAndStarve() {
        assertTrue(namesInPool(workers = 2, tasks = 50).size <= 2)
        val done = java.util.concurrent.atomic.AtomicInteger()
        TinyPool(2).use { pool -> repeat(10) { pool.submit { done.incrementAndGet() } } }
        assertEquals(10, done.get())
        assertEquals(2, overflow())
        Executors.newFixedThreadPool(1).use { assertEquals("안쪽 일이 시작도 못 했어요", waitInsidePool(it)) }
        Executors.newFixedThreadPool(2).use { assertEquals("안쪽 일", waitInsidePool(it)) }
    }

    @Test
    fun interruptIsARequest() {
        assertEquals("정리하고 끝", stopPolitely())
        assertTrue(ignoresRequest())
        assertEquals("자다가 깼어요", wakesFromSleep())
    }
}
