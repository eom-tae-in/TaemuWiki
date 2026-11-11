// 03-06 상태 머신 예제의 동작 검증 (모든 타깃에서 같은 결과)
package core.foundations.programming

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StateMachinesTest {
    @Test
    fun happyPath() {
        assertEquals(
            listOf("PLACED --PAY--> PAID", "PAID --SHIP--> SHIPPED", "SHIPPED --DELIVER--> DELIVERED"),
            runOrder(listOf(OrderEvent.PAY, OrderEvent.SHIP, OrderEvent.DELIVER)),
        )
    }

    @Test
    fun invalidEventsAreRejected() {
        assertEquals(
            listOf("PLACED: SHIP 거부", "PLACED --PAY--> PAID", "PAID --SHIP--> SHIPPED", "SHIPPED: CANCEL 거부", "SHIPPED --DELIVER--> DELIVERED", "DELIVERED: CANCEL 거부"),
            runOrder(listOf(OrderEvent.SHIP, OrderEvent.PAY, OrderEvent.SHIP, OrderEvent.CANCEL, OrderEvent.DELIVER, OrderEvent.CANCEL)),
        )
    }

    @Test
    fun functionAndTableAgreeOnEveryPair() {
        for (s in OrderState.entries) for (e in OrderEvent.entries) {
            assertEquals(next(s, e), nextByTable(s, e), "$s + $e")
        }
    }

    @Test
    fun endStatesAcceptNothing() {
        for (e in OrderEvent.entries) {
            assertNull(next(OrderState.DELIVERED, e))
            assertNull(next(OrderState.CANCELLED, e))
        }
    }

    @Test
    fun flagsAllowNonsense() {
        assertTrue(impossibleCombination())
    }

    @Test
    fun quizAnswers() {
        assertEquals(OrderState.CANCELLED, next(OrderState.PAID, OrderEvent.CANCEL))   // 1번
        assertEquals(5, orderTransitions.size)                                         // 2번: 허용된 전이는 5개
        assertEquals(20, OrderState.entries.size * OrderEvent.entries.size)            // 2번: 조합은 20개
    }
}
