@file:OptIn(ExperimentalCoroutinesApi::class)

package conc.cases

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.debug.DebugProbes
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class CasesJvmTest {
    private val cores = Runtime.getRuntime().availableProcessors()

    @Test
    fun blockedWorkersDelayUnrelatedWork() = runBlocking<Unit> {
        println("코어 $cores")
        for (customers in listOf(cores / 2, cores * 2, cores * 4)) {
            println("손님 $customers: 막음 ${sumWhileAsking(customers) { price(it) }}, 옮김 ${sumWhileAsking(customers) { priceOffDefault(it) }}")
        }
        assertTrue(sumWhileAsking(cores * 4) { price(it) } > 150.milliseconds)
        assertTrue(sumWhileAsking(cores * 4) { priceOffDefault(it) } < 150.milliseconds)
    }

    // region heartbeat-test
    @Test
    fun priceLetsOthersRun() = runBlocking<Unit> {
        assertEquals(0, heartbeatsDuring { price("라떼") })              // 막는 코드: 아무도 못 끼어든다
        assertTrue(heartbeatsDuring { priceOffDefault("라떼") } > 5)     // 고친 코드
    }
    // endregion

    // region probes
    @Test
    fun probesCountTheLeak() = DebugProbes.withDebugProbes {
        runBlocking {
            val shop = Shop()
            repeat(30) { LeakyBoard(shop).apply { open(); close() } }
            delay(50.milliseconds)
            val places = DebugProbes.dumpCoroutinesInfo()
                .mapNotNull { info -> info.lastObservedStackTrace().firstOrNull { "conc.cases" in it.className } }
                .groupingBy { "${it.fileName}:${it.lineNumber}" }.eachCount()
            println(places)
            shop.closed = true
            assertTrue(30 in places.values)
        }
    }
    // endregion

    @Test
    fun leakedScreensStayInMemory() = runBlocking<Unit> {
        val shop = Shop()
        println("새는 화면 ${aliveAfterClosing(30) { LeakyBoard(shop) }}, 고친 화면 ${aliveAfterClosing(30) { Board(shop) }}")
        assertEquals(30, aliveAfterClosing(30) { LeakyBoard(shop) })
        assertEquals(0, aliveAfterClosing(30) { Board(shop) })
        shop.closed = true
    }
}
