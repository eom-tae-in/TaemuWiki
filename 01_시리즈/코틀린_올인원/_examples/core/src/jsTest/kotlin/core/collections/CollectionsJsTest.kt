package core.collections

import kotlin.test.Test
import kotlin.test.assertEquals

class CollectionsJsTest {
    @Test
    fun removingWhileLoopingSkipsSilently() {
        assertEquals(listOf(4), mutableListOf(2, 4, 6).also(::removeWrong))
    }

    @Test
    fun readOnlyIsNotImmutable() {
        val numbers: List<Int> = listOf(1, 2)
        @Suppress("UNCHECKED_CAST")
        (numbers as MutableList<Int>).add(3)
        assertEquals(listOf(1, 2, 3), numbers)
    }
}
