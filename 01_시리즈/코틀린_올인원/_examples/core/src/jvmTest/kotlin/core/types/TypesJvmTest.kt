// 10-05, 10-06 예제의 JVM 동작
package core.types

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TypesJvmTest {
    @Test
    fun boxedNumbersAndIdentity() {
        assertEquals(true to true, boxedIdentity(100))       // Integer 캐시(-128..127)
        assertEquals(true to false, boxedIdentity(10_000))   // 박싱할 때마다 새 객체
    }

    @Test
    fun brokenHashContract() {
        assertEquals(2, hashSetOf(BrokenPoint(1, 2), BrokenPoint(1, 2)).size)
        assertEquals(listOf(true, false, true), lostInTheSet())
    }

    @Test
    fun literalsRememberTheirType() {
        assertEquals(listOf<String?>("Int", "Int"), typeNames(listOf(1, 2)))
        assertEquals(listOf<String?>("Long", "Long"), typeNames(listOf(1, 2L)))
        assertEquals(listOf<String?>("Int", "Double"), typeNames(listOf(1, 2.0)))
    }

    @Test
    fun uncheckedCastFailsLater() {
        val names = pretendStrings(listOf("a", 1))
        val failure = runCatching { names[1].length }.exceptionOrNull()
        assertTrue(failure is ClassCastException)
    }

    @Test
    fun floatPrecision() {
        assertEquals(true, precision()[3])
    }
}
