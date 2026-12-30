package exercise.functions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FunctionsTest {
    @Test
    fun countWhereCallsTheFunctionForEachItem() {
        var calls = 0
        assertEquals(2, countWhere(listOf(3, 8, 12)) { calls++; it > 5 })
        assertEquals(3, calls)
        assertEquals(0, countWhere(emptyList<String>()) { true })
        assertEquals(1, countWhere(listOf("가", " "), String::isBlank))
    }

    @Test
    fun pipelineAppliesStepsInOrder() {
        val clean = pipeline(String::trim, String::uppercase, { "$it!" })
        assertEquals("KOTLIN!", clean("  kotlin "))
        assertEquals("a!b", pipeline({ it + "!" }, { it + "b" })("a"))
        assertEquals("그대로", pipeline()("그대로"))
    }

    @Test
    fun pipelineDoesNothingUntilCalled() {
        var calls = 0
        val counted = pipeline({ calls++; it })
        assertEquals(0, calls)
        assertEquals(listOf("가", "나"), listOf("가", "나").map(counted))
        assertEquals(2, calls)
    }

    @Test
    fun countCharHandlesLongText() {
        assertEquals(2, countChar("바나나", '나'))
        assertEquals(0, countChar("", '나'))
        assertEquals(100_000, countChar("ab".repeat(100_000), 'a'))
    }

    @Test
    fun retryStopsAtTheFirstSuccess() {
        val failed = mutableListOf<Int>()
        assertEquals("3번째", retry(5, onFail = { failed += it }) { if (it == 3) "${it}번째" else null })
        assertEquals(listOf(1, 2), failed)
        assertNull(retry(2) { null })
        assertNull(retry(0) { "부르지 않는다" })
    }
}
