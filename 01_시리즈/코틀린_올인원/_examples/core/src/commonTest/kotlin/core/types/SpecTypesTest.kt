package core.types

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SpecTypesTest {
    @Test
    fun intersectionOffersBothMembers() {
        assertEquals(listOf("과자 1500원", "제주 90000원"), labels())
    }

    @Test
    fun definitelyNonNullDropsTheQuestionMark() {
        val name: String = firstOr(listOf<String?>(null, "가"), "이름 없음")
        assertEquals("이름 없음", name)
        assertEquals(3, firstOr(listOf(3), 0))
    }

    @Test
    fun literalFollowsItsNeighbours() {
        val longs: List<Long> = sizes
        assertEquals(listOf(1L, 2L, 3L), longs)
        assertTrue(hasOne(listOf(1L, 5L)))
    }
}
