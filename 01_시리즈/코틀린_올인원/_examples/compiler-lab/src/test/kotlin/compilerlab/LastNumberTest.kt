package compilerlab

import compilerlab.stages.lastTwoNumbers
import kotlin.test.Test
import kotlin.test.assertEquals

class LastNumberTest {
    @Test fun loopStopsAtTheLargestInt() =
        assertEquals(listOf(Int.MAX_VALUE - 1, Int.MAX_VALUE), lastTwoNumbers())
}
