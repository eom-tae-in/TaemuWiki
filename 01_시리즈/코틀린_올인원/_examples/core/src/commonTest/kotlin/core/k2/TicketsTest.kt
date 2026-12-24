package core.k2

import kotlin.test.Test
import kotlin.test.assertEquals

class TicketsTest {
    @Test fun orCheckNarrowsToTheCommonSupertype() =
        assertEquals(listOf(50, 30, 0), listOf(Child(), Senior(), "어른").map(::rateOf))
}
