package core.collections

import kotlin.test.Test
import kotlin.test.assertFailsWith

class CollectionsNativeTest {
    @Test
    fun removingWhileLoopingFails() {
        assertFailsWith<ConcurrentModificationException> { removeWrong(mutableListOf(2, 4, 6)) }
    }

    @Test
    fun arrayBoundsAreChecked() {
        assertFailsWith<IndexOutOfBoundsException> { intArrayOf(1)[3] }
    }
}
