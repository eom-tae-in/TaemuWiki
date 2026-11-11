// 03-03 함수와 스코프 예제의 동작 검증 (모든 타깃에서 같은 결과)
package core.foundations.programming

import kotlin.test.Test
import kotlin.test.assertEquals

class FunctionsAndScopeTest {
    @Test
    fun parametersReceiveArguments() {
        assertEquals(32.0, bmiOfSample(), absoluteTolerance = 1e-9)   // 실수는 허용 오차로 비교한다(01-02)
    }

    @Test
    fun namesAreVisibleOnlyInTheirScope() {
        assertEquals(listOf("안녕, 코틀린", "1의 제곱=1", "2의 제곱=4"), scopeDemo())
    }

    @Test
    fun innerNameShadowsOuter() {
        assertEquals(listOf("바깥", "안쪽", "바깥"), shadowingDemo())
    }

    @Test
    fun recursionStacksAndUnwinds() {
        assertEquals(120L, factorial(5))
        assertEquals(1L, factorial(0))
        assertEquals(
            listOf("→ countdown(2)", "→ countdown(1)", "→ countdown(0)", "← countdown(0)", "← countdown(1)", "← countdown(2)"),
            countdownTrace(2),
        )
    }

    @Test
    fun loopGivesSameResult() {
        assertEquals(factorial(20), factorialLoop(20))
        assertEquals(1000, depthOf(1000))
    }

    @Test
    fun quizAnswers() {
        assertEquals(6, countdownTrace(2).size)                 // 1번: 들어감 3번 + 나옴 3번
        assertEquals(-4249290049419214848L, factorial(21))      // 2번: Long 범위를 넘어 오버플로
    }
}
