package core.stdlib

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TourTest {
    @Test
    fun bothFindTheSameAnswer() {
        val orders = listOf("라테", "차", "라테", "빵", "차", "라테")
        assertEquals("라테", mostOrderedByHand(orders))
        assertEquals("라테", mostOrdered(orders))
        assertNull(mostOrdered(emptyList()))
    }

    @Test
    fun aTieGoesToTheFirst() {
        assertEquals("차", mostOrdered(listOf("차", "빵")))
        assertEquals("차", mostOrderedByHand(listOf("차", "빵")))
    }

    @Test
    fun threePackagesInOneSentence() =
        assertEquals("하나 더, 2.5km, 30m 안에", delivery(1.5, 2.0, listOf("쿠키")).removePrefix("쿠키 "))
}
