package core.tooling

import kotlin.test.Test
import kotlin.test.assertEquals

class QuickFixesTest {
    @Test
    fun receiptUsesBothNames() {
        assertEquals("다온 님, 라테 4500원", receipt(Guest("다온"), Menu("라테", 4500)))
    }

    @Test
    fun fixedCodeGivesTheSameAnswer() {
        for (days in listOf(emptyList(), listOf(7), listOf(3, 8, 20))) {
            assertEquals(Draft.lateCount(days), Fixed.lateCount(days))
        }
        assertEquals(2, Fixed.lateCount(listOf(3, 8, 20)))

        for (names in listOf(emptyList(), listOf("다온", "가람"))) {
            assertEquals(Draft.firstGuest(names), Fixed.firstGuest(names))
        }
        assertEquals("없음", Fixed.firstGuest(emptyList()))
    }

    @Test
    fun sequenceChangesTheOrderOfWork() {
        val prices = listOf(4500, 3000, 6000)
        val eager = mutableListOf<String>()
        val lazy = mutableListOf<String>()

        assertEquals(labels(prices, eager::add), labelsBySequence(prices, lazy::add))

        assertEquals(listOf("거르기 4500", "거르기 3000", "거르기 6000", "붙이기 4500", "붙이기 6000"), eager)
        assertEquals(listOf("거르기 4500", "붙이기 4500", "거르기 3000", "거르기 6000", "붙이기 6000"), lazy)
    }
}
