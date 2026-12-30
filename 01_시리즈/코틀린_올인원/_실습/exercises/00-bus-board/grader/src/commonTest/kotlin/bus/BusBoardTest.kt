package bus

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

private val NINE = Instant.parse("2026-12-30T09:00:00Z")

private class HandClock : Clock {
    var time = NINE
    var step = Duration.ZERO
    override fun now(): Instant = time.also { time += step }
}

private class FakeServer {
    var text = """[{"bus":"302","minutes":12,"seats":3},{"bus":"143","minutes":4,"seats":12}]"""
    var status = HttpStatusCode.OK
    var failure: Throwable? = null
    var gate: CompletableDeferred<Unit>? = null
    val asked = mutableListOf<List<String>>()

    val engine = MockEngine { request ->
        asked += request.url.rawSegments
        gate?.await()
        failure?.let { throw it }
        respond(text, status)
    }
}

@OptIn(ExperimentalCoroutinesApi::class) // runCurrent
class BusBoardTest {
    private val clock = HandClock()
    private val server = FakeServer()
    private val shelf = MemoryShelf()
    private val api = BusApi(server.engine, "https://bus.example")
    private val store = ArrivalStore(shelf)
    private fun board() = BusBoard("강남역", api, store, clock)

    // 1단계
    @Test
    fun step1_readsBusesAndIgnoresExtraFields() = runTest {
        assertEquals(listOf(Coming("302", 12), Coming("143", 4)), api.load("강남역"))
    }

    @Test
    fun step1_stopNameIsOneSegment() = runTest {
        api.load("서울역/2번 출구")
        assertEquals(2, server.asked.single().filter { it.isNotEmpty() }.size)
    }

    @Test
    fun step1_everyFailureBecomesOne() = runTest {
        server.status = HttpStatusCode.BadGateway
        assertFailsWith<BusUnavailable> { api.load("강남역") }
        server.status = HttpStatusCode.OK
        server.text = "점검 중이에요"
        assertFailsWith<BusUnavailable> { api.load("강남역") }
        server.failure = Error("Fail to fetch") // 브라우저의 실패는 Exception이 아니다
        assertFailsWith<BusUnavailable> { api.load("강남역") }
    }

    @Test
    fun step1_cancellationStaysCancellation() = runTest {
        server.failure = CancellationException("그만")
        assertFailsWith<CancellationException> { api.load("강남역") }
    }

    // 2단계
    @Test
    fun step2_whatWasSavedComesBack() {
        val saved = Saved(NINE, listOf(Arrival("143", NINE + 4.minutes)))
        store.save("강남역", saved)
        assertEquals(saved, ArrivalStore(shelf).load("강남역"))
        assertNull(store.load("서울역"))
    }

    @Test
    fun step2_brokenTextIsNothing() {
        shelf.write("강남역", """{"savedAt":""")
        assertNull(store.load("강남역"))
    }

    // 3단계
    @Test
    fun step3_soonestFirst() {
        val arrivals = listOf(Arrival("302", NINE + 12.minutes), Arrival("143", NINE + 4.minutes))
        assertEquals(listOf("143 · 4분 뒤", "302 · 12분 뒤"), rowsAt(NINE, arrivals))
    }

    @Test
    fun step3_minutesAreRoundedDown() {
        val arrivals = listOf(Arrival("143", NINE + 4.minutes))
        assertEquals(listOf("143 · 3분 뒤"), rowsAt(NINE + 1.seconds, arrivals))
        assertEquals(listOf("143 · 1분 뒤"), rowsAt(NINE + 3.minutes, arrivals))
        assertEquals(listOf("143 · 곧 도착"), rowsAt(NINE + 3.minutes + 1.seconds, arrivals))
        assertEquals(listOf("143 · 곧 도착"), rowsAt(NINE + 4.minutes, arrivals))
        assertEquals(emptyList(), rowsAt(NINE + 4.minutes + 1.seconds, arrivals))
    }

    // 4단계
    @Test
    fun step4_startsLoadingThenShows() = runTest {
        val board = board()
        assertEquals(BoardState.Loading, board.state.value)
        board.refresh()
        assertEquals(BoardState.Showing(listOf("143 · 4분 뒤", "302 · 12분 뒤")), board.state.value)
    }

    @Test
    fun step4_justReceivedMinutesAreShownAsTheyAre() = runTest {
        clock.step = 1.seconds // 진짜 시계는 읽을 때마다 조금씩 흐른다
        val board = board()
        board.refresh()
        assertEquals(BoardState.Showing(listOf("143 · 4분 뒤", "302 · 12분 뒤")), board.state.value)
    }

    @Test
    fun step4_showsSavedWhileWaiting() = runTest {
        board().refresh()
        clock.time = NINE + 3.minutes
        val gate = CompletableDeferred<Unit>().also { server.gate = it }
        val board = board()
        val job = launch { board.refresh() }
        runCurrent()
        assertEquals(BoardState.Showing(listOf("143 · 1분 뒤", "302 · 9분 뒤"), "3분 전 정보예요"), board.state.value)
        gate.complete(Unit)
        job.join()
        assertEquals(BoardState.Showing(listOf("143 · 4분 뒤", "302 · 12분 뒤")), board.state.value)
    }

    @Test
    fun step4_offlineKeepsTheSavedBuses() = runTest {
        val board = board()
        board.refresh()
        server.failure = Error("Fail to fetch")
        board.refresh()
        assertEquals(BoardState.Showing(listOf("143 · 4분 뒤", "302 · 12분 뒤"), "방금 전 정보예요"), board.state.value)
        clock.time = NINE + 5.minutes
        board.refresh()
        assertEquals(BoardState.Showing(listOf("302 · 7분 뒤"), "5분 전 정보예요"), board.state.value)
    }

    @Test
    fun step4_saysWhyThereIsNothing() = runTest {
        val board = board()
        server.failure = Error("Fail to fetch")
        board.refresh()
        assertEquals(BoardState.Empty("연결을 확인해 주세요"), board.state.value)
        server.failure = null
        server.text = "[]"
        board.refresh()
        assertEquals(BoardState.Empty("오는 버스가 없어요"), board.state.value)
    }

    @Test
    fun step4_oldBusesAreNotShownOffline() = runTest {
        board().refresh()
        clock.time = NINE + 30.minutes
        server.failure = Error("Fail to fetch")
        val board = board()
        board.refresh()
        assertEquals(BoardState.Empty("연결을 확인해 주세요"), board.state.value)
    }

    @Test
    fun step4_doesNotBlameTheNetworkBeforeAsking() = runTest {
        board().refresh()
        clock.time = NINE + 30.minutes
        server.gate = CompletableDeferred()
        val board = board()
        board.tick()
        assertEquals(BoardState.Loading, board.state.value)
        val job = launch { board.refresh() }
        runCurrent()
        assertEquals(BoardState.Loading, board.state.value)
        job.cancelAndJoin()
    }

    @Test
    fun step4_tickCountsDownWithoutAsking() = runTest {
        val board = board()
        board.refresh()
        clock.time = NINE + 5.minutes
        board.tick()
        assertEquals(BoardState.Showing(listOf("302 · 7분 뒤")), board.state.value)
        assertEquals(1, server.asked.size)
    }

    @Test
    fun step4_overlappingRefreshAsksOnce() = runTest {
        val gate = CompletableDeferred<Unit>().also { server.gate = it }
        val board = board()
        val first = launch { board.refresh() }
        runCurrent()
        board.refresh()
        gate.complete(Unit)
        first.join()
        assertEquals(1, server.asked.size)
        board.refresh()
        assertEquals(2, server.asked.size)
    }

    @Test
    fun step4_cancelledRefreshCanBeTriedAgain() = runTest {
        server.gate = CompletableDeferred()
        val board = board()
        val job = launch { board.refresh() }
        runCurrent()
        job.cancelAndJoin()
        assertEquals(BoardState.Loading, board.state.value)
        server.gate = null
        board.refresh()
        assertTrue(board.state.value is BoardState.Showing)
    }
}
