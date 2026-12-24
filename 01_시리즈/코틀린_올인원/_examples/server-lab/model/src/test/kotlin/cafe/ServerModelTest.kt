package cafe

import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher

class ServerModelTest {
    @Test
    fun oneThreadHoldingEachOrderTakesTurns() {
        val threads = Executors.newSingleThreadExecutor()
        val server = cafeServer(threads, ::blockingOrder)
        assertTrue(rush(server, guests = 10) >= 500.milliseconds)
        server.stop(0)
        threads.shutdownNow()
    }

    @Test
    fun oneThreadLettingGoServesEveryoneTogether() {
        val threads = Executors.newSingleThreadExecutor()
        val scope = CoroutineScope(threads.asCoroutineDispatcher())
        val server = cafeServer(threads) { scope.suspendingOrder(it) }
        assertTrue(rush(server, guests = 100) < 3.seconds)
        server.stop(0)
        threads.shutdownNow()
    }

    @Test
    fun virtualThreadsServeEveryoneTogether() {
        assertTrue(hundredAtOnce { waitInLock() } < 3.seconds)
        assertTrue(loadMany(200, virtualThreads) < 5.seconds)
    }
}
