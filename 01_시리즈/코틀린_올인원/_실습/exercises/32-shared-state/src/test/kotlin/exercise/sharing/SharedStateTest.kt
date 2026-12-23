package exercise.sharing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class SharedStateTest {
    @Test
    fun `1 - 여러 스레드가 드나들어도 맞는다`() = runTest {
        val gate = Gate()
        withContext(Dispatchers.Default) {
            repeat(50) { launch { repeat(1000) { gate.enter(); gate.leave() } } }
        }
        assertEquals(0, gate.crowd().now)
        assertTrue(gate.crowd().most in 1..50)
    }

    @Test
    fun `1 - 가장 많았던 수를 기억한다`() {
        val gate = Gate()
        repeat(3) { gate.enter() }
        repeat(2) { gate.leave() }
        gate.enter()
        assertEquals(Crowd(now = 2, most = 3), gate.crowd())
    }

    @Test
    fun `2 - 한 번에 둘까지만 하고 차례를 지킨다`() = runTest {
        var running = 0
        var most = 0
        val result = listOf(300, 100, 100, 100).mapAtMost(2) {
            most = maxOf(most, ++running)
            delay(it.milliseconds)
            running--
            it + 1
        }
        assertEquals(listOf(301, 101, 101, 101), result)
        assertEquals(2 to 300L, most to currentTime)
    }

    @Test
    fun `2 - 하나가 실패하면 모두 멈춘다`() = runTest {
        assertFailsWith<IllegalStateException> {
            listOf(1, 2, 3).mapAtMost(2) { if (it == 2) error("실패") else delay(1000.milliseconds) }
        }
        assertEquals(0, currentTime)
    }

    @Test
    fun `3 - 함께 불러도 한 번만 받는다`() = runTest {
        var issued = 0
        val valid = mutableSetOf<String>()
        val holder = PassHolder({ it !in valid }) { delay(100.milliseconds); "출입증 ${++issued}".also(valid::add) }
        assertEquals(List(3) { "출입증 1" }, List(3) { async { holder.pass() } }.awaitAll())
        valid.clear()
        assertEquals(List(3) { "출입증 2" }, List(3) { async { holder.pass() } }.awaitAll())
        assertEquals(200, currentTime)
    }

    @Test
    fun `4 - 서로 주고받아도 멈추지 않고 모자라면 옮기지 않는다`() = runTest {
        val (a, b, c, d) = List(4) { Purse(it, 10) }
        val bank = Bank(listOf(a, b, c, d)) { delay(100.milliseconds) }
        val results = listOf(
            async { bank.move(a, b, 7) },
            async { bank.move(b, a, 5) },
            async { bank.move(a, b, 9) },
            async { bank.move(c, d, 3) },
        ).awaitAll()
        assertEquals(listOf(true, true, false, true), results)
        assertEquals(listOf(8, 12, 7, 13), listOf(a, b, c, d).map { it.coins })
        assertEquals(200, currentTime)
    }

    @Test
    fun `5 - 같은 열쇠는 한 번, 다른 열쇠는 함께 불러온다`() = runTest {
        val loads = mutableListOf<String>()
        val shelf = Shelf<String, Int> { key -> loads += key; delay(100.milliseconds); key.length }
        val lengths = listOf("책", "책", "연필").map { async { shelf.get(it) } }.awaitAll()
        assertEquals(listOf(1, 1, 2), lengths)
        assertEquals(listOf("책", "연필"), loads)
        assertEquals(100, currentTime)
    }

    @Test
    fun `5 - 실패는 기억하지 않는다`() = runTest {
        var tries = 0
        val shelf = Shelf<String, Int> { if (++tries == 1) error("없음") else 42 }
        assertFailsWith<IllegalStateException> { shelf.get("책") }
        assertEquals(42, shelf.get("책"))
        assertEquals(42, shelf.get("책"))
        assertEquals(2, tries)
    }
}
