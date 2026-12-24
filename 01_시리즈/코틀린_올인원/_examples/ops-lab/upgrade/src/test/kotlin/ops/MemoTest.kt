package ops

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MemoTest {
    // region hidden
    @Test
    fun twoEmptyMemosBreakTheOldRule() {
        assertFailsWith<NullPointerException> { lengthIfSame(null, null) }
        assertEquals(0, lengthIfSameFixed(null, null))
    }
    // endregion

    @Test
    fun sameMemoHasItsLength() {
        assertEquals(2, lengthIfSame("라테", "라테"))
        assertEquals(2, lengthIfSameFixed("라테", "라테"))
    }
}
