// 10-05 예제의 JavaScript 동작
package core.types

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TypesJsTest {
    @Test
    fun numbersShareOneRepresentation() {
        val whole: Any = 4.0
        assertTrue(whole is Int)      // 4.0과 4가 JavaScript에서는 같은 숫자다
        assertEquals("정수 4", kindOf(whole))
    }

    @Test
    fun longIsNotAJavaScriptNumber() {
        val big: dynamic = 9_007_199_254_740_993L
        assertEquals("object", jsTypeOf(big))
    }

    @Test
    fun changedKeyMayStillBeFound() {
        assertEquals(listOf(true, true, true), lostInTheSet())   // 2.4.21의 JS에서는 우연히 찾는다
    }

    @Test
    fun floatKeepsDoublePrecision() {
        assertEquals(false, precision()[3])
    }
}
