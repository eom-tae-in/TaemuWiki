// 03-03 §6 플랫폼 동작 검증 (JVM 전용): 너무 깊은 재귀는 StackOverflowError로 끝난다.
// 한계 깊이는 스레드 스택 크기와 프레임 크기에 따라 달라서, 여기서는 충분히 큰 값으로만 확인한다.
package core.foundations.programming

import kotlin.test.Test
import kotlin.test.assertFailsWith

class FunctionsAndScopeJvmTest {
    @Test
    fun tooDeepRecursionOverflowsTheStack() {
        assertFailsWith<StackOverflowError> { depthOf(10_000_000) }
    }
}
