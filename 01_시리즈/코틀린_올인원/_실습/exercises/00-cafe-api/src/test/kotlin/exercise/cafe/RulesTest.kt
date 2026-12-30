package exercise.cafe

import exercise.cafe.Status.CANCELLED
import exercise.cafe.Status.MAKING
import exercise.cafe.Status.PICKED_UP
import exercise.cafe.Status.READY
import exercise.cafe.Status.WAITING
import kotlin.test.Test
import kotlin.test.assertEquals

class RulesTest {
    @Test
    fun `1 - 상태는 정해진 길로만 바뀐다`() {
        val allowed = Status.entries.flatMap { from ->
            Status.entries.filter { from.canMoveTo(it) }.map { from to it }
        }
        val expected = setOf(WAITING to MAKING, WAITING to CANCELLED, MAKING to READY, READY to PICKED_UP)
        assertEquals(expected, allowed.toSet())
    }

    @Test
    fun `1 - 잘못된 점을 한꺼번에 알려 준다`() {
        assertEquals(emptyList(), NewOrder("라테", cups = 10).problems())
        assertEquals(listOf("1잔에서 10잔까지 주문할 수 있어요"), NewOrder("라테", cups = 11).problems())
        assertEquals(
            listOf("메뉴를 적어 주세요", "1잔에서 10잔까지 주문할 수 있어요"),
            NewOrder("  ", cups = 0).problems(),
        )
        assertEquals(listOf("메뉴 이름은 50자까지예요"), NewOrder("라".repeat(51)).problems())
    }
}
