// 07-06 예제 검증 — 여기 있는 것은 모든 타깃에서 같아야 한다
package core.intro

import kotlin.test.Test
import kotlin.test.assertEquals

class PlatformLayersTest {
    @Test
    fun sameEverywhere() {
        assertEquals(Int.MIN_VALUE, nextOf(Int.MAX_VALUE))
        assertEquals(listOf(0, 7_000, 12_000), listOf(7, 18, 19).map(::ticketPrice))
        assertEquals("점수: 4.5", scoreText(4.5))        // 소수점 아래가 있으면 모양도 같다
        assertEquals(2, share(7, 3))
    }
}
