package core.tooling

import kotlin.test.Test
import kotlin.test.assertEquals

// region sales
class SalesTest {
    @Test
    fun averageOfThree() =
        assertEquals(4500, averagePrice(listOf(4500, 3000, 6000)))

    @Test
    fun averageOfNothing() =
        assertEquals(0, averagePrice(emptyList()))
}
// endregion
