// 07-02 예제 검증 — 세 시기의 코드가 같은 결과를 낸다
package core.intro

import kotlin.test.Test
import kotlin.test.assertEquals

class ThroughTimeTest {
    @Test
    fun threeStylesAgree() {
        val cases = listOf(
            Delivery.Shipped(0) to "오늘 도착해요",
            Delivery.Shipped(2) to "2일 남았어요",
            Delivery.Arrived to "도착했어요",
        )
        for ((delivery, expected) in cases) {
            assertEquals(expected, message10 { delivery })
            assertEquals(expected, message13 { delivery })
            assertEquals(expected, message22 { delivery })
        }
    }
}
