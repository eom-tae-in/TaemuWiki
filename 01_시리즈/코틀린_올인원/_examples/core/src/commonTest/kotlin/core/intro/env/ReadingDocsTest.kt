package core.intro.env

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

// region doc-test
class ReadingDocsTest {
    @Test
    fun coerceInKeepsValueInsideRange() {
        assertEquals(100, 130.coerceIn(0, 100))   // 넘치면 최댓값
        assertEquals(0, (-5).coerceIn(0, 100))    // 모자라면 최솟값
        assertEquals(40, 40.coerceIn(0, 100))     // 안에 있으면 그대로
    }

    @Test
    fun coerceInRejectsReversedRange() {
        assertFailsWith<IllegalArgumentException> { 40.coerceIn(100, 0) }   // 예시 주석에 적힌 실패 조건
    }
}
// endregion

class PagesTest {
    @Test
    fun lastPageMayBeShorter() {
        assertEquals(listOf(listOf("a", "b"), listOf("c")), pages(listOf("a", "b", "c"), perPage = 2))
        assertEquals(emptyList(), pages(emptyList(), perPage = 2))
        assertFailsWith<IllegalArgumentException> { pages(listOf("a"), perPage = 0) }
        assertEquals(100, safeVolume(130))
    }
}
