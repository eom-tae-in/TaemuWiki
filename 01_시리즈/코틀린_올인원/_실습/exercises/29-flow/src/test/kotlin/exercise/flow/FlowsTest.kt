package exercise.flow

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@OptIn(ExperimentalCoroutinesApi::class)
class FlowsTest {
    private val pages = mapOf(1 to Page(listOf("가", "나"), 2), 2 to Page(emptyList(), 5), 5 to Page(listOf("다"), null))

    @Test
    fun `1 - 마지막 쪽까지 이어서 내보낸다`() = runTest {
        assertEquals(listOf("가", "나", "다"), allItems { pages.getValue(it) }.toList())
    }

    @Test
    fun `1 - 필요한 쪽만 부른다`() = runTest {
        val loaded = mutableListOf<Int>()
        val items = allItems { loaded += it; pages.getValue(it) }
        assertEquals(emptyList(), loaded)
        assertEquals(listOf("가", "나"), items.take(2).toList())
        assertEquals(listOf(1), loaded)
    }

    @Test
    fun `2 - 앞 값과의 차이를 내보낸다`() = runTest {
        assertEquals(listOf(5, -3, 0), flowOf(1, 6, 3, 3).changes().toList())
        assertEquals(emptyList(), flowOf(7).changes().toList())
    }

    @Test
    fun `2 - 다시 수집하면 처음부터 센다`() = runTest {
        val changes = flowOf(10, 20).changes()
        assertEquals(listOf(10), changes.toList())
        assertEquals(listOf(10), changes.toList())
    }

    @Test
    fun `3 - 두 번까지 쉬었다 다시 한다`() = runTest {
        var tries = 0
        var finished = 0
        val news = flow { if (++tries < 3) throw ServerBusy() else emit("새 소식") }
        assertEquals(listOf("새 소식"), news.orSaved(listOf("옛 소식")) { finished++ }.toList())
        assertEquals(200L, currentTime)
        assertEquals(1, finished)
    }

    @Test
    fun `3 - 끝내 안 되면 저장한 것을 내보낸다`() = runTest {
        var tries = 0
        var finished = 0
        val busy = flow<String> { tries++; throw ServerBusy() }
        assertEquals(listOf("가", "나"), busy.orSaved(listOf("가", "나")) { finished++ }.toList())
        assertEquals(3, tries)
        assertEquals(1, finished)
    }

    @Test
    fun `3 - 다른 예외는 지나보낸다`() = runTest {
        var tries = 0
        var finished = 0
        val broken = flow<String> { tries++; error("버그") }
        assertFailsWith<IllegalStateException> { broken.orSaved(listOf("가")) { finished++ }.toList() }
        assertEquals(1, tries)
        assertEquals(1, finished)
    }

    @Test
    fun `3 - 중간에 그만 받아도 끝을 알린다`() = runTest {
        var finished = 0
        assertEquals(listOf("가"), flowOf("가", "나").orSaved(emptyList()) { finished++ }.take(1).toList())
        assertEquals(1, finished)
    }

    @Test
    fun `4 - 느리게 받아도 잃지 않는다`() = runTest {
        val bell = Doorbell()
        val seen = mutableListOf<String>()
        val job = launch { bell.rings().collect { seen += it; delay(10) } }
        runCurrent()
        assertEquals(1, bell.listenerCount)
        repeat(200) { bell.ring("손님 $it") }
        delay(5000)
        assertEquals(List(200) { "손님 $it" }, seen)
        job.cancelAndJoin()
        assertEquals(0, bell.listenerCount)
    }

    @Test
    fun `4 - 고장 나면 그 예외로 끝나고 등록을 푼다`() = runTest {
        val bell = Doorbell()
        val seen = mutableListOf<String>()
        launch { delay(10); bell.ring("택배"); bell.breakDown(IllegalStateException("전지 없음")) }
        val error = assertFailsWith<IllegalStateException> { bell.rings().collect { seen += it } }
        assertEquals("전지 없음", error.message)
        assertEquals(listOf("택배"), seen)
        assertEquals(0, bell.listenerCount)
    }

    private fun picking(vararg picks: Pair<Long, String>) = flow {
        for ((after, city) in picks) {
            delay(after)
            emit(city)
        }
    }

    @Test
    fun `5 - 도시를 바꾸면 앞의 물음을 그만둔다`() = runTest {
        val answered = mutableListOf<String>()
        val weather = weatherOf(picking(0L to "서울", 50L to "부산")) { delay(100); answered += it; it.length }
        assertEquals(listOf(Weather.Asking("서울"), Weather.Asking("부산"), Weather.Known("부산", 2)), weather.toList())
        assertEquals(listOf("부산"), answered)
        assertEquals(150L, currentTime)
    }

    @Test
    fun `5 - 같은 도시는 다시 묻지 않는다`() = runTest {
        var asked = 0
        weatherOf(picking(0L to "서울", 50L to "서울", 200L to "서울")) { asked++; delay(100); 3 }.toList()
        assertEquals(1, asked)
    }

    @Test
    fun `5 - 한 번 실패해도 이어진다`() = runTest {
        val weather = weatherOf(picking(0L to "섬", 50L to "서울")) { if (it == "섬") throw WeatherUnavailable() else 7 }
        assertEquals(
            listOf(Weather.Asking("섬"), Weather.Unknown("섬"), Weather.Asking("서울"), Weather.Known("서울", 7)),
            weather.toList(),
        )
    }

    @Test
    fun `5 - 다른 예외는 숨기지 않는다`() = runTest {
        assertFailsWith<IllegalStateException> { weatherOf(listOf("서울").asFlow()) { error("버그") }.toList() }
    }
}
