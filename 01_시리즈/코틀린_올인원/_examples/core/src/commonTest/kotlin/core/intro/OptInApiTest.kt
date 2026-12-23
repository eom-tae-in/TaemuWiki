// 07-05 예제 검증
package core.intro

import kotlin.test.Test
import kotlin.test.assertEquals

class OptInApiTest {
    @Test
    fun callerOfHomeMessageNeedsNoOptIn() {
        assertEquals("만화 어때요?", homeMessage(listOf("소설", "만화", "만화")))
        assertEquals("아직 추천할 것이 없어요", homeMessage(emptyList()))
    }

    @Test
    @OptIn(ExperimentalRecommendation::class)
    fun propagatedApiNeedsOptIn() {
        assertEquals("소설", recommendOr(emptyList(), default = "소설"))
    }
}
