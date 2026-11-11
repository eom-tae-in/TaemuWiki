// 03-05 프로그래밍 패러다임 예제의 동작 검증 (모든 타깃에서 같은 결과)
package core.foundations.programming

import kotlin.test.Test
import kotlin.test.assertEquals

class ParadigmsTest {
    @Test
    fun threeStylesSameAnswer() {
        assertEquals(6_000, totalProcedural(sampleItems))
        assertEquals(6_000, totalObjectOriented(sampleItems))
        assertEquals(6_000, totalFunctional(sampleItems))
    }

    @Test
    fun cartKeepsItsOwnRule() {
        val cart = Cart()
        sampleItems.forEach { cart.add(it) }
        assertEquals(2, cart.size)   // 수량 0인 포도는 담지 않았다
    }

    @Test
    fun immutableDataMakesCopies() {
        val cheaper = discounted(sampleItems, 10)
        assertEquals(5_400, totalFunctional(cheaper))
        assertEquals(1_000, sampleItems[0].price)   // 원래 목록은 그대로
    }

    @Test
    fun sharedMutableStateChangesResults() {
        assertEquals(listOf(9_000, 5_000), sharedStateSurprise())
    }

    @Test
    fun quizAnswers() {
        val withMelon = sampleItems + Item("멜론", 8_000, 2)
        assertEquals(22_000, totalFunctional(withMelon))   // 2번
        assertEquals(totalProcedural(withMelon), totalObjectOriented(withMelon))
    }
}
