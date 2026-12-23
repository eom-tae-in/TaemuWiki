@file:OptIn(ExperimentalCoroutinesApi::class)

package conc.practice

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.reactive.asFlow
import kotlinx.coroutines.reactor.mono
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.io.File
import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.measureTime

class PracticeJvmTest {
    @Test
    fun futuresCrossBothWays() = runBlocking<Unit> {
        val menus = MenuForJava(this) { delay(5.milliseconds); listOf("라떼") }
        assertEquals("라떼", firstMenu(menus.loadAsync()))
        assertEquals("홍차", firstMenu(CompletableFuture.completedFuture(listOf("홍차"))))
    }

    @Test
    fun mainIsMissingOnPlainJvm() {
        val withoutTestModule = System.getProperty("java.class.path").split(File.pathSeparator)
            .filterNot { "kotlinx-coroutines-test" in it }.joinToString(File.pathSeparator)
        val java = File(System.getProperty("java.home"), "bin/java").path
        val process = ProcessBuilder(java, "-cp", withoutTestModule, "conc.practice.NoMainKt")
            .redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        println(output.lines().take(2).joinToString("\n"))
        assertContains(output, "Module with the Main dispatcher is missing")
    }

    @Test
    fun reactive() = runBlocking<Unit> {
        val feed = PriceFeed()
        assertEquals("라떼 4500원", priceTag(feed, "라떼"))
        assertEquals("모카 없음", priceTag(feed, "모카"))
        assertEquals(listOf("라떼 4500원", "라떼 4700원", "라떼 5000원"), priceBoard(feed).toList())
        assertEquals("라떼 완성", Kitchen().cookMono("라떼").block(Duration.ofSeconds(1)))
        assertEquals(listOf("굽기", "담기"), Kitchen().stepsFlux().collectList().block())
        println("인사: ${greet().contextWrite { it.put("손님", "민지") }.block()} / ${greet().block()}")
        val all = mutableListOf<String>().also { takeAll(it) }
        val ten = mutableListOf<String>().also { takeByTen(it) }
        println("전부: $all")
        println("열씩: $ten")
    }

    @Test
    fun asksForOneAndStops() = runBlocking<Unit> {
        val log = mutableListOf<String>()
        orders(log).asFlow().buffer(1).first()
        assertEquals(listOf("1개 주세요", "그만 주세요"), log)
    }

    @Test
    fun disposingCancelsTheChildToo() = runBlocking<Unit> {
        val started = CompletableDeferred<Unit>()
        val childEnded = CompletableDeferred<Throwable?>()
        val subscription = mono {
            launch { started.complete(Unit); awaitCancellation() }.invokeOnCompletion { childEnded.complete(it) }
            awaitCancellation()
        }.subscribe()
        started.await()
        subscription.dispose()
        assertIs<CancellationException>(childEnded.await())
    }

    @Test
    fun blocking() = runBlocking<Unit> {
        val stock = Stock(OldStock())
        val eight = measureTime { List(8) { async { stock.count("라떼") } }.awaitAll() }
        println("여덟 번: $eight")
        assertTrue(eight >= 200.milliseconds)
        println("계산실에서: ${waitForTurn(null)} / IO에서: ${waitForTurn(Dispatchers.IO)}")
        println("동시에: ${atOnce()} / 자물쇠 안: ${mostPinned()} / 코어 ${Runtime.getRuntime().availableProcessors()}")
    }

    @Test
    fun nestedRunBlockingHangs() {
        val one = Executors.newSingleThreadExecutor { Thread(it).apply { isDaemon = true } }
        val worker = one.asCoroutineDispatcher()
        val answer = CompletableFuture.supplyAsync { runBlocking { openScreen(Settings(worker), worker) } }
        assertFailsWith<TimeoutException> { answer.get(500, TimeUnit.MILLISECONDS) }
        one.shutdownNow()
        assertEquals("설정: 어두운 화면", runBlocking { openScreen(Settings(Dispatchers.IO), Dispatchers.Default) })
        val log = mutableListOf<String>().also { sharedLoop(it) }
        assertEquals(listOf("바깥 본문", "바깥 자식", "안쪽 시작", "안쪽 끝"), log)
    }

    // region shop-test
    private class FakePrices : PriceApi {
        override fun today(menu: String): Mono<Int> = if (menu == "라떼") Mono.just(4_500) else Mono.empty()
        override fun changes(menu: String): Flux<Int> = Flux.just(4_500, 4_500, 4_700)
    }

    @Test
    fun showsWhatItKnows() = runTest {
        val worker = StandardTestDispatcher(testScheduler)
        val shop = ShopFront({ menu -> if (menu == "라떼") 7 else error("창고가 닫혔어요") }, FakePrices(), worker)
        assertEquals(MenuCard("라떼", 4_500, 7), shop.card("라떼"))
        assertEquals(MenuCard("모카", null, null), shop.card("모카"))
        assertEquals(listOf(4_500, 4_700), shop.priceChanges("라떼").toList())
        assertEquals(0, currentTime)
    }
    // endregion

    @Test
    fun javaGetsTheCard() = runBlocking<Unit> {
        val forJava = ShopFrontForJava(ShopFront({ 7 }, FakePrices()), this)
        val card = async(Dispatchers.IO) { forJava.cardAsync("라떼").get() }
        assertEquals(MenuCard("라떼", 4_500, 7), card.await())
    }
}
