package core.collections

import kotlin.test.Test
import kotlin.test.assertFailsWith

class CollectionsWasmTest {
    @Test
    fun removingWhileLoopingFails() {
        assertFailsWith<ConcurrentModificationException> { removeWrong(mutableListOf(2, 4, 6)) }
    }

    @Test
    fun readOnlyListRefusesTheCast() {
        val numbers: List<Int> = listOf(1, 2)
        @Suppress("UNCHECKED_CAST")
        assertFailsWith<ClassCastException> { (numbers as MutableList<Int>).add(3) }
    }

    @Test
    fun arrayBoundsAreChecked() {
        assertFailsWith<IndexOutOfBoundsException> { intArrayOf(1)[3] }
    }
}
