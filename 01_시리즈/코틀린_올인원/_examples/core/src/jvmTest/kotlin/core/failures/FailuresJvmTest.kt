package core.failures

import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FailuresJvmTest {
    @Test
    fun throwsAppearsInTheSignature() {
        val declared = ConfigReader::class.java.declaredMethods.associate { it.name to it.exceptionTypes.map { type -> type.simpleName } }
        assertEquals(listOf("BrokenFormatException"), declared["read"])
        assertEquals(emptyList(), declared["readSilently"])
    }

    @Test
    fun divisionByZeroThrows() {
        assertEquals("/ by zero", assertFailsWith<ArithmeticException> { divide(10, 0) }.message)
    }

    @Test
    fun deepRecursionIsAnError() {
        fun deep(level: Int): Int = deep(level + 1) + 1
        assertEquals("Error 쪽", familyOf(assertFailsWith<StackOverflowError> { deep(0) }))
        assertEquals("Exception", familyOf(IOException()))
    }

    @Test
    fun filesCloseThemselves() {
        val file = File.createTempFile("failures", ".log")
        try {
            file.writeText("정상\n오류 1\n오류 2\n")
            assertEquals(2, countErrors(file))
            assertEquals(2, countErrorsShorter(file))
        } finally {
            file.delete()
        }
    }
}
