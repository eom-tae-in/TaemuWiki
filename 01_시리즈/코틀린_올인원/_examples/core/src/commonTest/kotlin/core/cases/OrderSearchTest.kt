package core.cases

import kotlin.test.Test
import kotlin.test.assertEquals

class OrderSearchTest {
    private val orders = List(200) { SearchedOrder(" 손님$it ", 3_000 + it) }

    // region looked
    @Test
    fun sequenceLooksAgainAndAgain() {
        val byList = OrderSearch(orders).apply { byList("손님1") }
        val bySequence = OrderSearch(orders).apply { bySequence("손님1") }
        assertEquals(200, byList.looked)
        assertEquals(419, bySequence.looked)   // 200 + 200 + 열 건을 찾느라 19
    }
    // endregion

    @Test
    fun bothShowTheSamePage() {
        val list = OrderSearch(orders).byList("손님1")
        val sequence = OrderSearch(orders).bySequence("손님1")
        assertEquals(listOf(list.count, list.total), listOf(sequence.count, sequence.total))
        assertEquals(list.firstTen, sequence.firstTen)
    }
}
