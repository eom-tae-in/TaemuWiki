// 언어 보장 검증: 모든 타깃에서 같은 결과여야 한다.
package core.functions

import kotlin.test.Test
import kotlin.test.assertEquals

class ClosuresTest {
    @Test
    fun eachCounterHasItsOwnCapturedVariable() {
        assertEquals(listOf(1, 2, 1), counterDemo())
    }

    @Test
    fun lambdaSeesLaterChangesOfCapturedVar() {
        assertEquals(listOf("안녕, 코틀린", "안녕, 자바"), captureSeesLaterChanges())
    }

    @Test
    fun lambdaCanModifyOuterVar() {
        assertEquals(9, sumOfPositives(listOf(4, -2, 5, 0, -1)))
    }

    @Test
    fun forLoopVariableIsFreshEachIteration() {
        assertEquals(listOf(0, 1, 2), forLoopCaptures())
    }

    @Test
    fun whileLoopSharesOneVariable() {
        assertEquals(listOf(3, 3, 3), whileLoopCaptures())
    }

    @Test
    fun valCaptureWorksAfterFunctionReturns() {
        val hello = makeGreeter("안녕")
        assertEquals("안녕, 하나", hello("하나"))
        assertEquals("안녕, 두리", hello("두리"))
    }

    @Test
    fun quizAnswers() {
        assertEquals(20, quizLaterChange())
        val numbers = listOf(4, -2, 5, 0, -1)
        assertEquals(sumOfPositives(numbers), sumOfPositivesWithoutCapture(numbers))
    }

    @Test
    fun capturedVariableOutlivesTheCall() {
        val counter = makeCounter()   // makeCounter는 이미 반환했지만
        counter()
        counter()
        assertEquals(3, counter())    // count는 계속 살아 있다
    }
}
