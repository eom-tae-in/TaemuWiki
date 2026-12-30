package cafe

import kotlin.test.Test
import kotlin.test.assertEquals

class BoardTest {
    @Test
    fun firstOrderLeavesFirst() {
        val board = Board()
        board.add("라떼")
        board.add("모카")
        board.finishFirst()
        assertEquals(listOf("모카"), board.orders.value)
    }
}
