package exercise.generator

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GeneratorTest {
    @Test
    fun yieldsValuesInOrder() {
        val it = generate { yieldValue(1); yieldValue(2); yieldValue(3) }
        assertEquals(listOf(1, 2, 3), it.asSequence().toList())
    }

    @Test
    fun runsLazilyAndStopsAtEachYield() {
        val log = mutableListOf<String>()
        val it = generate {
            log += "시작"
            yieldValue("가")
            log += "가 다음"
            yieldValue("나")
            log += "끝"
        }
        assertEquals(emptyList(), log, "hasNext() 전에는 실행하지 않는다")
        assertTrue(it.hasNext())
        assertEquals(listOf("시작"), log)
        assertEquals("가", it.next())
        assertEquals("나", it.next())
        assertEquals(listOf("시작", "가 다음"), log, "두 번째 yield에서 멈춰 있다")
        assertFalse(it.hasNext())
        assertEquals(listOf("시작", "가 다음", "끝"), log)
    }

    @Test
    fun localVariablesSurviveBetweenYields() {
        val fib = generate {
            var a = 0
            var b = 1
            while (true) {
                yieldValue(a)
                val next = a + b
                a = b
                b = next
            }
        }
        assertEquals(listOf(0, 1, 1, 2, 3, 5, 8, 13), fib.asSequence().take(8).toList())
    }

    @Test
    fun nextAfterEndThrows() {
        val it = generate<Int> { }
        assertFalse(it.hasNext())
        assertFailsWith<NoSuchElementException> { it.next() }
    }
}
