package core.stdlib

import kotlin.test.Test
import kotlin.test.assertEquals

class LedgerTest {
    @Test
    fun linesWithoutANumberAreSkipped() =
        assertEquals(6_500, sumLines(sequenceOf("라테 5000", "메모", "", "버스 1500")))
}
