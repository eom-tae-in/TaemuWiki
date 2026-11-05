// 02-01 · 02-02 · 09-02 변수와 참조 예제의 동작 검증 (모든 타깃에서 같은 결과)
package core.foundations.memory

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

class VariablesAndMemoryTest {
    @Test
    fun eachCallHasItsOwnLocals() {
        assertEquals(6, area(2, 3))
        assertEquals(26, totalArea())
    }

    @Test
    fun objectOutlivesTheFrameThatCreatedIt() {
        assertEquals(2, useBox())
        assertNotSame(makeBox(), makeBox())   // 부를 때마다 새 객체
    }

    @Test
    fun twoVariablesCanReferToOneObject() {
        assertEquals(listOf(99, 99), sharedReference())
        val first = Box(1)
        val second = first
        assertSame(first, second)
    }

    @Test
    fun valFixesReferenceNotObject() {
        assertEquals(5, valFixesOnlyTheReference())
    }

    @Test
    fun reassigningOneVariableDoesNotChangeAnother() {
        assertEquals(listOf(10, 20), reassignOnlyChangesOneVariable())
    }

    @Test
    fun recursionStacksFrames() {
        assertEquals(100, depth(100))
    }

    @Test
    fun quizAnswers() {
        // 1번: 같은 객체를 가리키는 변수 셋
        val a = Box(1)
        val b = a
        val c = Box(1)
        b.count = 7
        assertEquals(listOf(7, 7, 1), listOf(a.count, b.count, c.count))
    }
}
