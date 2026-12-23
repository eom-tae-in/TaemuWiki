package core.failures

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FailuresWasmTest {
    @Test
    fun divisionByZeroThrows() {
        assertEquals("Division by zero", assertFailsWith<ArithmeticException> { divide(10, 0) }.message)
    }
}
