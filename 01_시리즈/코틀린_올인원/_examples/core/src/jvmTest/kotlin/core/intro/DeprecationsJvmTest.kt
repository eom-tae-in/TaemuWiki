// 07-04 예제의 JVM 확인 — 숨긴 함수도 컴파일된 파일에는 남아 있다(이미 컴파일된 코드가 계속 돌아가도록)
package core.intro

import kotlin.test.Test
import kotlin.test.assertEquals

class DeprecationsJvmTest {
    @Test
    fun hiddenFunctionStaysInTheClassFile() {
        val method = Class.forName("core.intro.DeprecationsKt").getDeclaredMethod("calcTax", Int::class.java)
        assertEquals(1_100, method.invoke(null, 1_000))
    }
}
