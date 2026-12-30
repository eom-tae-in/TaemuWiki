package core.idioms

import kotlin.test.Test
import kotlin.test.assertEquals

class ReviewPracticeTest {
    // region visits
    private val visits = listOf(
        Visit("하나", "850"),
        Visit("두리", "915"),
        Visit("세나", null),
        Visit("네오", "9시 반"),
    )
    // endregion

    @Test
    fun beforeHidesTwoPeople() = assertEquals("두리,", lateNamesBefore(visits))

    @Test
    fun afterTellsWhoWasUnreadable() =
        assertEquals(LateReport(listOf("두리"), listOf("세나", "네오")), lateReport(visits))
}
