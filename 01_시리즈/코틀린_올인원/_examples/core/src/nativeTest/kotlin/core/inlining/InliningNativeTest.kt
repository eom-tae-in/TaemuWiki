// 17-01 예제의 플랫폼별 동작
package core.inlining

import kotlin.test.Test
import kotlin.test.assertEquals

class InliningNativeTest {
    @Test
    fun lambdaIdentity() {
        assertEquals(true to false, sameObjects())
    }
}
