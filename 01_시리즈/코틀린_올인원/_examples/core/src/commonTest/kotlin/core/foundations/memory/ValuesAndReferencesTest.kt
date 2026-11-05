// 02-02 값과 참조 예제의 동작 검증 (모든 타깃에서 같은 결과)
package core.foundations.memory

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

class ValuesAndReferencesTest {
    @Test
    fun aliasSharesOneObject() {
        assertEquals(listOf("사과", "배"), aliasingList())
    }

    @Test
    fun copyIsIndependent() {
        val (original, copy) = copyBreaksTheLink()
        assertEquals(listOf("사과"), original)
        assertEquals(listOf("사과", "배"), copy)
    }

    @Test
    fun functionReceivesReference() {
        assertEquals(listOf("코틀린", "기본"), callerSeesTheChange())
        val mine = listOf("코틀린")
        assertEquals(listOf("코틀린", "기본"), withDefaultTag(mine))
        assertEquals(listOf("코틀린"), mine)
    }

    @Test
    fun immutableObjectsBehaveLikeValues() {
        assertEquals(listOf("코틀린!", "코틀린"), immutableValuesLookCopied())
    }

    @Test
    fun structuralVersusReferentialEquality() {
        assertEquals(listOf(false, true, true, false), equalityExamples())
    }

    @Test
    fun mutatingAKeyChangesItsHash() {
        // 집합에서 찾을지는 플랫폼 구현마다 다르므로(02-02 §9) 공통 테스트에서는 원인만 확인한다
        val tag = Tag("코틀린")
        val before = tag.hashCode()
        tag.name = "자바"
        assertNotEquals(before, tag.hashCode())
        lookUpAfterMutation()   // 어느 플랫폼에서나 예외 없이 끝난다 (결과는 정해져 있지 않다)
    }

    @Test
    fun quizAnswers() {
        // 1번: 복사한 목록의 원소는 같은 객체를 가리킨다 (얕은 복사)
        val boxes = mutableListOf(Box(1))
        val copied = boxes.toMutableList()
        copied[0].count = 9
        assertEquals(9, boxes[0].count)
        assertNotSame(boxes, copied)
        assertSame(boxes[0], copied[0])
        // 2번
        assertEquals(DataPoint(1, 2), DataPoint(1, 2))
    }
}
