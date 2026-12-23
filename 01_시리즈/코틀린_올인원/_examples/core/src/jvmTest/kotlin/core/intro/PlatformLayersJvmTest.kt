// 07-06 예제의 JVM 동작
package core.intro

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PlatformLayersJvmTest {
    @Test
    fun jvmBehavior() {
        assertEquals("점수: 5.0", scoreText(5.0))
        assertFailsWith<ArithmeticException> { share(10, 0) }
    }
}
