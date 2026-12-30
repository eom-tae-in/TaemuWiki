package exercise.coroutines

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class BasicsTest {
    @Test
    fun `1 - 시작과 끝을 적고 결과를 돌려준다`() = runTest {
        val log = mutableListOf<String>()
        assertEquals(7, logged(log, "셈") { delay(10); log += "세는 중"; 7 })
        assertEquals(listOf("셈 시작", "세는 중", "셈 끝"), log)
    }

    @Test
    fun `1 - 실패를 적고 다시 던진다`() = runTest {
        val log = mutableListOf<String>()
        assertFailsWith<IllegalStateException> { logged(log, "셈") { error("고장") } }
        assertEquals(listOf("셈 시작", "셈 실패"), log)
    }

    @Test
    fun `2 - 겹쳐서 더한다`() = runTest {
        val prices = mapOf("사과" to 1000, "배" to 2000, "귤" to 300)
        val total = totalPrice(prices.keys.toList()) { delay(prices.getValue(it).toLong() / 10); prices.getValue(it) }
        assertEquals(3300, total)
        assertEquals(200L, currentTime)
        assertEquals(0, totalPrice(emptyList()) { 1 })
    }

    private object TownLibrary : Library {
        override suspend fun findMember(name: String): Int { delay(50); return name.length }

        override suspend fun borrowed(memberId: Int): List<String> { delay(100); return List(memberId) { "책$it" } }

        override suspend fun lateFee(memberId: Int): Int { delay(200); return memberId * 100 }
    }

    @Test
    fun `3 - 회원을 찾은 뒤 둘을 겹친다`() = runTest {
        assertEquals("하늘: 책0, 책1 / 200원", memberCard(TownLibrary, "하늘"))
        assertEquals(250L, currentTime)
    }

    @Test
    fun `4 - 모두 되면 순서대로`() = runTest {
        val times = mapOf("가1" to 300L, "가2" to 100L)
        assertEquals(listOf(300, 100), reserveAll(listOf("가1", "가2")) { delay(times.getValue(it)); times.getValue(it).toInt() })
        assertEquals(300L, currentTime)
    }

    @Test
    fun `4 - 하나가 없으면 나머지도 멈춘다`() = runTest {
        val reserved = mutableListOf<String>()
        val result = reserveAll(listOf("가1", "나1", "다1")) { seat ->
            delay(if (seat == "나1") 100 else 500)
            if (seat == "나1") throw NoSeat(seat)
            reserved += seat
            1
        }
        assertNull(result)
        assertEquals(100L, currentTime)
        delay(1000)
        assertEquals(emptyList(), reserved)
    }

    @Test
    fun `4 - 다른 예외는 그대로 나온다`() = runTest {
        assertFailsWith<IllegalStateException> { reserveAll(listOf("가1")) { error("서버 고장") } }
    }

    @Test
    fun `5 - 멈추고 이어 간다`() = runTest {
        val watch = Stopwatch(StandardTestDispatcher(testScheduler))
        try {
            watch.start()
            watch.start()
            assertEquals(0, watch.seconds)
            advanceTimeBy(2500)
            assertEquals(2, watch.seconds)
            watch.pause()
            advanceTimeBy(5000)
            assertEquals(2, watch.seconds)
            watch.start()
            advanceTimeBy(1500)
            assertEquals(3, watch.seconds)
        } finally {
            watch.close()
        }
        watch.start()
        advanceTimeBy(5000)
        assertEquals(3, watch.seconds)
    }
}
