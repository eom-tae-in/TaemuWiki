// 07-06 예제의 JavaScript 동작
package core.intro

import kotlin.test.Test
import kotlin.test.assertEquals

class PlatformLayersJsTest {
    @Test
    fun jsBehavior() {
        assertEquals("점수: 5", scoreText(5.0))     // JS의 숫자에는 5와 5.0의 구분이 없다
        assertEquals(0, share(10, 0))               // Kotlin 2.4.21의 JS: 예외 없이 0
    }
}
