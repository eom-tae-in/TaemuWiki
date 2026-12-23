package conc.sharing

import conc.logOf
import conc.timed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ClosedSendChannelException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SharingTest {
    @Test
    fun oneThreadStillRaces() = runTest {
        val wallet = CarelessWallet(1000)
        assertEquals(listOf("100 커피: 샀어요", "100 케이크: 샀어요"), timed { buyTwice(wallet, it) })
        assertEquals(-400, wallet.points)
    }

    @Test
    fun mutexKeepsPoints() = runTest {
        val wallet = LockedWallet(1000)
        assertEquals(listOf("100 커피: 샀어요", "100 케이크: 포인트가 모자라요"), timed { buyTwice(wallet, it) })
        assertEquals(300, wallet.points)
    }

    @Test
    fun confinementIsNotMutex() = runTest {
        val wallet = ConfinedWallet(1000, StandardTestDispatcher(testScheduler))
        assertEquals(listOf("100 커피: 샀어요", "100 케이크: 샀어요"), timed { buyTwice(wallet, it) })
        assertEquals(-400, wallet.points)
    }

    @Test
    fun plusAssignReadsFirst() = runTest {
        val prices = listOf(700, 500, 300)
        assertEquals(300, totalLost(prices))
        assertEquals(1500, totalKept(prices))
        assertEquals(1500, totalReturned(prices))
    }

    @Test
    fun countersOnDefault() = runTest {
        val plain = countPlainly(Dispatchers.Default)
        println("그냥 세기: $plain")
        assertTrue(plain <= 100_000)
        assertEquals(100_000, countAtomically(Dispatchers.Default))
        assertEquals(100_000, countConfined(Dispatchers.Default))
        assertEquals(100_000, countConfinedAtOnce(Dispatchers.Default))
        assertEquals(100_000, countSeparately(Dispatchers.Default))
    }

    @Test
    fun atomicFunctionNames() {
        assertEquals(
            listOf(
                "fetchAndAdd(5) = 10", "addAndFetch(5) = 20", "exchange(1) = 20",
                "compareAndSet(9, 0) = false", "compareAndSet(1, 0) = true", "load() = 0",
            ),
            atomicNames(),
        )
    }

    @Test
    fun atomicHelpers() = runTest {
        val seats = SeatCounter(500)
        val taken = Channel<Unit>(Channel.UNLIMITED)
        crowd(Dispatchers.Default, coroutines = 10, times = 100) { if (seats.take()) taken.send(Unit) }
        taken.close()
        var count = 0
        for (one in taken) count++
        assertEquals(500, count)

        val busiest = Busiest()
        assertEquals(listOf(3, 7, 7), listOf(3, 7, 5).map(busiest::record))

        val board = SalesBoard()
        val state = SalesState()
        crowd(Dispatchers.Default, coroutines = 10, times = 100) { board.sold(700); state.sold(700) }
        assertEquals(Sales(1000, 700_000), board.now())
        assertEquals(Sales(1000, 700_000), state.now())
        assertEquals(listOf(false, true), comparesReferences())
    }

    @Test
    fun oneKeyInOrder() = runTest {
        assertEquals(
            listOf("0 민지 들어감", "100 민지 나옴", "100 준호 들어감", "200 준호 나옴", "200 서연 들어감", "300 서연 나옴"),
            timed { shareKey(it) },
        )
    }

    @Test
    fun mutexIsNotReentrant() = runTest {
        assertTrue(stuck())
        assertEquals("이미 쥐고 있어요", lockTwiceWithOwner())
        val notebook = SafeNotebook()
        notebook.add("가")
        notebook.addAll(listOf("나", "다"))
        assertEquals(listOf("가", "나", "다"), notebook.all())
    }

    @Test
    fun cancellationReturnsTheKey() = runTest {
        assertEquals(listOf("0 민지 들어감", "100 서연 들어감", "400 서연 나옴"), timed { cancelHolderAndWaiter(it) })
    }

    @Test
    fun permitsLimitWaitingToo() = runTest {
        assertEquals(
            listOf("0 1 시작", "0 2 시작", "100 1 끝", "100 2 끝", "100 3 시작", "100 4 시작", "200 3 끝", "200 4 끝"),
            timed { downloadWithPermits(it) },
        )
        val onTwoThreads = timed { downloadOnTwoThreads(StandardTestDispatcher(testScheduler), it) }
        assertEquals((1..4).map { "0 $it 시작" } + (1..4).map { "100 $it 끝" }, onTwoThreads.sorted().sortedBy { it.substringBefore(" ").toInt() })
    }

    @Test
    fun actorHandlesOneAtATime() = runTest {
        val log = logOf { log ->
            coroutineScope {
                val wallet = WalletActor(this, 1000)
                coroutineScope {
                    for (item in listOf("커피", "케이크")) launch { log += "$item: ${wallet.spend(700)}" }
                }
                log += "남은 포인트 ${wallet.points()}"
                wallet.close()
                assertFailsWith<ClosedSendChannelException> { wallet.points() }
            }
        }
        assertEquals(listOf("커피: true", "케이크: false", "남은 포인트 300"), log)
    }

    @Test
    fun actorScopeCancelled() = runTest {
        val job = Job()
        val wallet = WalletActor(CoroutineScope(coroutineContext + job), 1000)
        val asking = launch { assertFailsWith<CancellationException> { wallet.spend(700) } }
        testScheduler.advanceTimeBy(50)
        job.cancel()
        asking.join()
    }

    @Test
    fun visibleInsideOneCoroutine() = runTest {
        assertEquals(10_000, oneCoroutineManyThreads(Dispatchers.Default))
        assertTrue(workUntilStopped(Dispatchers.Default))
    }
}
