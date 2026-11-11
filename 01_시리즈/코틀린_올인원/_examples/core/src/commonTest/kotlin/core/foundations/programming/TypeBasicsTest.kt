// 03-02 타입 기초 예제의 동작 검증 (모든 타깃에서 같은 결과)
package core.foundations.programming

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TypeBasicsTest {
    @Test
    fun operationsDependOnTypes() {
        val r = plusDependsOnType()
        assertEquals(7, r[0])
        assertEquals("34", r[1])
        assertEquals("34", r[2])
        assertEquals(7.0, r[3])
    }

    @Test
    fun subtypesFitWhereSupertypeIsExpected() {
        val r = subtypeExamples()
        assertEquals("값: 코틀린", r[0])
        assertEquals("값: 42", r[1])
        assertEquals(1.5, r[2])
        assertEquals(1.25, r[3])
    }

    @Test
    fun runtimeChecks() {
        assertEquals(3, lengthIfText("코틀린"))
        assertEquals(-1, lengthIfText(10))
        assertEquals(5, forceToInt(5))
        assertFailsWith<ClassCastException> { forceToInt("5") }
    }

    @Test
    fun quizAnswers() {
        assertEquals("123", "1" + 2 + 3)            // 1번: ("1" + 2) + 3
        val x: Any = 3.5
        assertEquals(3, if (x is Double) x.toInt() else 0)   // 2번: is로 확인한 뒤에 쓸 수 있다
        assertEquals(6.0, half(12))                  // 3번: Int → Number 자리
    }
}
