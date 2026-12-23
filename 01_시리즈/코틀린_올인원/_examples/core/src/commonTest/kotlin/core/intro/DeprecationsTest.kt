// 07-04 예제 검증 — 경고 단계의 함수는 여전히 잘 돌아간다
package core.intro

import kotlin.test.Test
import kotlin.test.assertEquals

class DeprecationsTest {
    @Test
    @Suppress("DEPRECATION")
    fun warningStageStillWorks() {
        assertEquals(priceWithTax(1_000), taxed(1_000))
        assertEquals(1_100, taxed(1_000))
    }
}
