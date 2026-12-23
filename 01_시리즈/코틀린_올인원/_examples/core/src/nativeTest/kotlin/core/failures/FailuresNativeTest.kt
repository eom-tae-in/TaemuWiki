package core.failures

import kotlin.test.Test
import kotlin.test.assertFailsWith

class FailuresNativeTest {
    @Test
    fun divisionByZeroThrows() {
        assertFailsWith<ArithmeticException> { divide(10, 0) }
    }
}
