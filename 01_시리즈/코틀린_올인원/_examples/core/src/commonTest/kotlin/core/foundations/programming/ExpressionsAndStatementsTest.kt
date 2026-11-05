// 03-01 식과 문 예제의 동작 검증 (모든 타깃에서 같은 결과)
package core.foundations.programming

import kotlin.test.Test
import kotlin.test.assertEquals

class ExpressionsAndStatementsTest {
    @Test
    fun ifAndWhenAreExpressions() {
        assertEquals("합격(A)", describeScore(95))
        assertEquals("합격(C)", describeScore(60))
        assertEquals("불합격(F)", describeScore(59))
    }

    @Test
    fun statementsChangeState() {
        assertEquals(55, sumUpTo(10))
        assertEquals(0, sumUpTo(0))
    }

    @Test
    fun argumentsAreEvaluatedLeftToRightAsWritten() {
        assertEquals(listOf("가로", "세로", "세로(이름)", "가로(이름)"), evaluationOrder())
    }

    @Test
    fun sideEffectsDependOnOrder() {
        assertEquals(21, sideEffectsAndOrder())
        assertEquals(2, counter)
    }

    @Test
    fun logicalOperatorsShortCircuit() {
        assertEquals(listOf("왼쪽", "왼쪽2", "a=false, b=true"), shortCircuit())
    }

    @Test
    fun callWithoutUsefulValueReturnsUnit() {
        assertEquals(Unit, unitValue())
    }

    @Test
    fun quizAnswers() {
        counter = 0
        assertEquals(12, next() * 10 + next())        // 1번: 1 * 10 + 2
        assertEquals("합격(B)", describeScore(85))     // 2번
    }
}
