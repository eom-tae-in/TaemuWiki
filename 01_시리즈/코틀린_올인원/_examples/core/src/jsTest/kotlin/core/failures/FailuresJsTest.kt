package core.failures

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class FailuresJsTest {
    @Test
    fun divisionByZeroIsZero() {
        assertEquals(0, divide(10, 0))
    }

    @Test
    fun engineErrorsAreNotExceptions() {
        fun deep(level: Int): Int = deep(level + 1) + 1
        val overflow = runCatching { deep(0) }.exceptionOrNull()
        assertFalse(overflow is Exception)
        assertEquals("RangeError: Maximum call stack size exceeded", overflow.toString())
        val typeError = runCatching { js("null.x") }.exceptionOrNull()
        assertFalse(typeError is Exception)
        assertEquals("Error 쪽", typeError?.let(::familyOf))
    }
}
