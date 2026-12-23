package core.functions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FunctionsJvmTest {
    @Test
    fun plainRecursionRunsOutOfStack() {
        assertFailsWith<StackOverflowError> { sumTo(1_000_000) }
        assertEquals(500_000_500_000, sumToTail(1_000_000))
    }

    @Test
    fun javaInterfaces() {
        assertEquals(listOf("실행", listOf("고", "자바", "코틀린"), 42), javaSam())
    }

    @Test
    fun referencesAreEqualButLambdasAreNot() {
        val first: (Int) -> Boolean = ::isEven
        val second: (Int) -> Boolean = ::isEven
        assertTrue(first == second)
        val oneLambda: (Int) -> Boolean = { isEven(it) }
        val sameText: (Int) -> Boolean = { isEven(it) }
        assertFalse(oneLambda == sameText)
    }

    @Test
    fun classesCanBeFunctionsOnTheJvm() {
        assertEquals(9_000, total(listOf(10_000), Discount(10)))
    }
}
