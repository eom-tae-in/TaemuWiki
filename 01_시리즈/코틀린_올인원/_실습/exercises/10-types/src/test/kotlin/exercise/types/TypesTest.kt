package exercise.types

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class TypesTest {
    @Test
    fun describesValues() {
        val values = listOf(null, 7, "", "코틀린", listOf(1, "둘"), 7L, setOf(1))
        assertEquals(listOf("없음", "정수 7", "빈 글자", "글자 3자", "목록 2개", "모름", "모름"), values.map { describe(it) })
    }

    @Test
    fun midpointNeverOverflows() {
        assertEquals(15, midpoint(10, 20))
        assertEquals(2_000_000_000, midpoint(2_000_000_000, 2_000_000_000))
        assertEquals(0, midpoint(Int.MIN_VALUE, Int.MAX_VALUE))
        assertEquals(-3, midpoint(-4, -3))
    }

    @Test
    fun comparesDoubles() {
        assertTrue(nearlyEqual(0.1 + 0.2, 0.3, 1e-9))
        assertFalse(nearlyEqual(1.0, 1.1, 1e-9))
        assertTrue(nearlyEqual(Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, 1e-9))
        assertFalse(nearlyEqual(Double.NaN, Double.NaN, 1e-9))
    }

    @Test
    fun bookNumbersIgnoreHyphens() {
        assertEquals(BookNumber("89-01"), BookNumber("8901"))
        assertNotEquals(BookNumber("8901"), BookNumber("8902"))
        assertFalse(BookNumber("8901").equals("8901"))
        assertEquals(1, hashSetOf(BookNumber("89-01"), BookNumber("8901"), BookNumber("8-901")).size)
    }

    @Test
    fun readsThePort() {
        assertEquals(8080, readPort(mapOf("port" to 8080)))
        assertEquals(8080, readPort(mapOf("port" to "8080")))
        for (bad in listOf(null, "팔공", 0, 70_000, 80.0)) {
            assertFailsWith<IllegalArgumentException>("$bad") { readPort(mapOf("port" to bad)) }
        }
        assertFailsWith<IllegalArgumentException> { readPort(emptyMap()) }
    }
}
