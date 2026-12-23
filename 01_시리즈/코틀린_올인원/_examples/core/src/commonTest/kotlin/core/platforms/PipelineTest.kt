package core.platforms

import kotlin.test.Test
import kotlin.test.assertEquals

class PipelineTest {
    @Test
    fun feeIsTheSameEverywhere() {
        assertEquals(0, feeFor(7))
        assertEquals(12_000, feeFor(8))
    }
}
