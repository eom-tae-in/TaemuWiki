package conc.flow

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@OptIn(ExperimentalCoroutinesApi::class)
class FlowTest {
    /** 로그마다 가상 시각을 붙인다. */
    private class TimedLog(private val scope: TestScope, private val lines: MutableList<String> = mutableListOf()) :
        MutableList<String> by lines {
        private val start = scope.currentTime
        override fun add(element: String) = lines.add("${scope.currentTime - start} $element")
    }

    private suspend fun logOf(block: suspend (MutableList<String>) -> Unit): List<String> =
        mutableListOf<String>().also { block(it) }

    private suspend fun TestScope.timed(block: suspend (MutableList<String>) -> Unit): List<String> =
        TimedLog(this).also { block(it) }.toList()

    @Test
    fun why() = runTest {
        assertEquals(
            listOf("0 가에 묻기", "100 나에 묻기", "200 다에 묻기", "300 화면 — 가: 1000원", "300 화면 — 나: 1000원", "300 화면 — 다: 1000원"),
            timed { showAll(it) },
        )
        assertEquals(
            listOf("0 가에 묻기", "100 화면 — 가: 1000원", "100 나에 묻기", "200 화면 — 나: 1000원", "200 다에 묻기", "300 화면 — 다: 1000원"),
            timed { showEach(it) },
        )
        assertEquals(listOf("가에 묻기"), logOf { onlyFirst(it) })
        assertEquals(3, asList(mutableListOf()).size)
        val heard = mutableListOf<String>()
        PriceBook(mutableListOf()).askEach(threeShops) { heard += it }
        assertEquals(3, heard.size)
    }

    @Test
    fun coldFlow() = runTest {
        assertEquals(
            listOf(
                "화면: 흐름을 만듦", "내려받기: 1쪽", "다듬기: 1쪽", "화면: 《1쪽》 보여 줌",
                "내려받기: 2쪽", "다듬기: 2쪽", "화면: 《2쪽》 보여 줌", "내려받기: 끝", "화면: 다음 줄",
            ),
            logOf { readOnce(it) },
        )
        assertEquals(
            listOf(
                "내려받기: 1쪽", "다듬기: 1쪽", "화면: 첫 쪽은 《1쪽》",
                "내려받기: 1쪽", "다듬기: 1쪽", "내려받기: 2쪽", "다듬기: 2쪽", "내려받기: 끝", "화면: 모두 2쪽",
            ),
            logOf { readTwice(it) },
        )
        assertEquals(listOf(listOf(1, 2, 3), 2, null, 6), terminals())
        assertEquals(
            listOf("0 둘 다 시작함", "0 숫자 1", "40 요일 월", "80 요일 화", "100 숫자 2", "120 요일 수"),
            timed { twoStreams(it) },
        )
        assertEquals(listOf("저장했다고 생각함"), logOf { forgotten(it) })
    }

    @Test
    fun operators() = runTest {
        assertEquals(
            listOf(
                listOf("3걸음", "5걸음", "5걸음", "2걸음"),
                listOf(3, 0, 5, 2),
                listOf(0, 3, 3, 3, 8, 13, 15),
                listOf("많이", 5, "많이", 5),
            ),
            stepReports(),
        )
        assertEquals(listOf("100×10", "200×20"), zipped())
        assertEquals(listOf("100×10", "200×10", "200×20", "300×20"), combined())
        assertEquals(listOf(100, 10, 200, 20, 300), merged())
        assertEquals(
            mapOf(
                "Concat" to listOf("코 1", "코 2", "코틀 1", "코틀 2"),
                "Merge" to listOf("코 1", "코 2", "코틀 1", "코틀 2"),
                "Latest" to listOf("코 1", "코틀 1", "코틀 2"),
            ),
            flattened(),
        )
        val asked = mutableListOf<String>()
        assertEquals(listOf("코틀 결과", "코틀린 결과"), searchResults(typing()) { asked += it; "$it 결과" }.toList())
        assertEquals(listOf("코틀", "코틀린"), asked)
        assertEquals(listOf(2.0, 3.0), listOf(1, 2, 3, 4).asFlow().averageOf(3).toList())
    }

    @Test
    fun contexts() = runTest {
        assertEquals(listOf("읽기: 화면", "보기: 화면", "읽기: 테스트", "보기: 테스트"), logOf { followsCollector(it) })
        assertEquals(listOf("읽기: 일꾼", "정렬: 일꾼", "꾸미기: 화면", "보기: 화면"), logOf { splitWork(it) })
        assertContains(violationMessage().orEmpty(), "Flow invariant is violated")
        assertEquals(7, rightReport { 7 }.first())
        assertEquals(7, halfReport { 7 }.first())
    }

    @Test
    fun buffering() = runTest {
        val runs = listOf(::plain, ::buffered, ::conflated, ::latestOnly).map { run -> timed { run(it) } }
        assertEquals(listOf("1050 저장: 3 끝", "850 저장: 3 끝", "600 저장: 3 끝", "550 저장: 3 끝"), runs.map { it.last() })
        assertEquals(listOf("100 저장: 1 시작", "350 저장: 3 시작"), runs[2].filter { "시작" in it })
        assertEquals(1, runs[3].count { "끝" in it })
        assertEquals(
            mapOf("기다림" to listOf(1, 2, 3, 4, 5, 6), "옛것 버림" to listOf(1, 5, 6), "새것 버림" to listOf(1, 2, 3)),
            overflowing(),
        )
    }

    @Test
    fun errors() = runTest {
        assertEquals(
            listOf("소식 1", "연결 닫음(연결 끊김)", "잡음: 연결 끊김", "저장해 둔 소식", "다음 줄"),
            logOf { withFallback(it) },
        )
        val broken = mutableListOf<String>()
        assertFailsWith<IllegalStateException> { brokenScreen(broken) }
        assertEquals(listOf("소식 1", "연결 닫음(화면이 깨짐)"), broken)
        assertEquals(listOf("소식 1", "연결 닫음(화면이 깨짐)", "catch가 잡음: 화면이 깨짐"), logOf { safeScreen(it) })
        assertEquals(
            listOf("0 연결 1", "0 첫 소식", "100 연결 2", "100 첫 소식", "300 연결 3", "300 첫 소식", "300 둘째 소식"),
            timed { log -> Flaky(2, log).news.retryNetwork(3).collect { log += it } },
        )
        assertFailsWith<NetworkException> { Flaky(5, mutableListOf()).news.retryNetwork(2).collect { } }
        assertFailsWith<IllegalStateException> { stubborn().collect { error("화면이 깨짐") } }
    }

    @Test
    fun cancelling() = runTest {
        assertEquals(
            listOf(
                "0 시계: 켬", "0 화면: 1초", "100 화면: 2초", "200 화면: 3초",
                "250 바깥: 화면을 닫음", "250 시계: 끔", "250 바깥: 다 정리됨",
            ),
            timed { leaveScreen(it) },
        )
        assertEquals(
            listOf(
                "0 시계: 켬", "0 화면: 1초", "100 화면: 2초", "100 시계: 끔",
                "100 완료 위: 중단됨", "100 완료 아래: 정상", "100 화면: 다음 줄",
            ),
            timed { takeTwo(it) },
        )
        assertEquals(listOf("시계: 켬", "화면: 1초", "화면: 2초", "시계: 끔", "화면: 다음 줄"), logOf { forAWhile(it) })
        assertEquals(listOf("1", "2", "3", "4"), logOf { stopAtTwo(fromList, it).join() })
        assertEquals(listOf("1", "2"), logOf { stopAtTwo(fromBuilder, it).join() })
        assertEquals(listOf("1", "2"), logOf { stopAtTwo(checked, it).join() })
    }

    private fun CoroutineScope.collecting(thermometer: Thermometer, seen: MutableList<Int>) =
        launch { thermometer.readings().collect { seen += it } }

    @Test
    fun callbacks() = runTest {
        val thermometer = Thermometer()
        val seen = mutableListOf<Int>()
        val job = collecting(thermometer, seen)
        runCurrent()
        assertEquals(1, thermometer.listenerCount)
        thermometer.change(20)
        thermometer.change(21)
        runCurrent()
        assertEquals(listOf(20, 21), seen)
        job.cancel()
        runCurrent()
        assertEquals(0, thermometer.listenerCount)

        val two = async { thermometer.readings().take(2).toList() }
        runCurrent()
        thermometer.change(1); thermometer.change(2); thermometer.change(3)
        assertEquals(listOf(1, 2), two.await())
        assertEquals(0, thermometer.listenerCount)

        val ended = async { thermometer.readings().toList() }
        runCurrent()
        thermometer.change(5)
        thermometer.disconnect()
        assertEquals(listOf(5), ended.await())

        val failed = async { runCatching { thermometer.readings().toList() } }
        runCurrent()
        thermometer.disconnect(NetworkException("건전지 없음"))
        assertEquals("건전지 없음", failed.await().exceptionOrNull()?.message)

        val full = async { thermometer.readings().buffer(2).toList() }
        runCurrent()
        repeat(5) { thermometer.change(it) }
        thermometer.disconnect()
        assertEquals(listOf(0, 1, 2), full.await())

        val leaky = runCatching { thermometer.leakyReadings().toList() }
        assertContains(leaky.exceptionOrNull()?.message.orEmpty(), "awaitClose")
        assertEquals(1, thermometer.listenerCount)
    }

    @Test
    fun concurrentProducers() = runTest {
        val shops = mapOf("느린 집" to 300, "빠른 집" to 100, "보통 집" to 200)
        assertEquals(listOf("600 느린 집, 빠른 집, 보통 집"), timed { it += oneByOne(shops).toList().joinToString() })
        assertEquals(listOf("300 빠른 집, 보통 집, 느린 집"), timed { it += together(shops).toList().joinToString() })
        val broken = assertFailsWith<IllegalStateException> { brokenTogether(shops).toList() }
        assertContains(broken.message.orEmpty(), "Emission from another coroutine is detected")
    }
}
