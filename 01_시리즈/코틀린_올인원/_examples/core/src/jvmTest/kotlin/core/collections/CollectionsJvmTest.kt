package core.collections

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CollectionsJvmTest {
    @Test
    fun readOnlyIsNotImmutable() {
        val numbers: List<Int> = listOf(1, 2)
        @Suppress("UNCHECKED_CAST")
        val sneaky = numbers as MutableList<Int>
        sneaky[0] = 9
        assertEquals(listOf(9, 2), numbers)
        assertFailsWith<UnsupportedOperationException> { sneaky.add(3) }
    }

    @Test
    fun builtListsRefuseChanges() {
        val numbers: List<Int> = buildList { add(1); add(2) }
        @Suppress("UNCHECKED_CAST")
        val sneaky = numbers as MutableList<Int>
        assertFailsWith<UnsupportedOperationException> { sneaky[0] = 9 }
    }

    @Test
    fun primitiveArraysAreJavaPrimitives() {
        assertEquals("int[]", IntArray(1).javaClass.typeName)
        assertEquals("java.lang.Integer[]", arrayOf(1).javaClass.typeName)
    }

    @Test
    fun removingWhileLoopingFails() {
        assertFailsWith<ConcurrentModificationException> { removeWrong(mutableListOf(2, 4, 6)) }
        assertEquals(listOf(1, 3), mutableListOf(1, 2, 3).also(::removeWrong))
    }

    @Test
    fun arrayBoundsAreChecked() {
        assertFailsWith<IndexOutOfBoundsException> { intArrayOf(1)[3] }
    }
}
