package exercise.channels

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.toList
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class ChannelsTest {
    @Test
    fun `1 - 거꾸로 세고 닫는다`() = runTest {
        assertEquals(listOf(3, 2, 1), countdown(3).toList())
    }

    @Test
    fun `1 - 취소하면 세는 코루틴도 끝난다`() = runTest {
        coroutineScope {
            val numbers = countdown(1_000_000)
            assertEquals(1_000_000, numbers.receive())
            numbers.cancel()
        }
    }

    @Test
    fun `2 - 손이 빈 사람이 다음 것을 가져간다`() = runTest {
        val result = shareWork(listOf(300, 100, 100, 100), workers = 2) { delay(it.milliseconds); it + 1 }
        assertEquals(listOf(301, 101, 101, 101), result)
        assertEquals(300, currentTime)
    }

    @Test
    fun `2 - 하나가 실패하면 모두 멈춘다`() = runTest {
        assertFailsWith<IllegalStateException> {
            shareWork(listOf(1, 2, 3), workers = 2) { if (it == 2) error("실패") else delay(1000.milliseconds) }
        }
        assertEquals(0, currentTime)
    }

    @Test
    fun `3 - 온 차례대로 모으고 모두 닫히면 닫는다`() = runTest {
        val sources = listOf(100, 150).map { gap ->
            Channel<Int>().also { launch { repeat(2) { turn -> delay(gap.milliseconds); it.send(gap * (turn + 1)) }; it.close() } }
        }
        assertEquals(listOf(100, 150, 200, 300), gather(sources).toList())
    }

    @Test
    fun `4 - 제때 답하면 둘째는 부르지 않는다`() = runTest {
        var asked = false
        assertEquals("가", askWithBackup(100.milliseconds, { delay(50.milliseconds); "가" }, { asked = true; "나" }))
        assertEquals(false to 50L, asked to currentTime)
    }

    @Test
    fun `4 - 늦으면 먼저 온 답을 쓰고 나머지는 취소한다`() = runTest {
        assertEquals("나", askWithBackup(100.milliseconds, { delay(900.milliseconds); "가" }, { delay(50.milliseconds); "나" }))
        assertEquals(150, currentTime)
    }

    @Test
    fun `5 - 단골을 먼저 만들고 받아 둔 주문은 모두 만든다`() = runTest {
        val served = mutableListOf<String>()
        coroutineScope {
            val desk = OrderDesk(this, limit = 2) { delay(100.milliseconds); "$it 완성" }
            launch { served += desk.order("국수") }
            launch { served += desk.order("김밥") }
            delay(10.milliseconds)
            launch { served += desk.order("만두", isRegular = true) }
            delay(10.milliseconds)
            desk.stop()
            assertFailsWith<IllegalStateException> { desk.order("라면") }
        }
        assertEquals(listOf("국수 완성", "만두 완성", "김밥 완성"), served)
        assertEquals(300, currentTime)
    }
}
