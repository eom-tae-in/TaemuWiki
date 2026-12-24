package core.stdlib

import kotlin.test.Test
import kotlin.test.assertFailsWith

class ReadlnTest {
    // region js
    @Test
    fun readingAKeyboardLineIsNotSupported() {
        assertFailsWith<UnsupportedOperationException> { readlnOrNull() }
    }
    // endregion
}
