package core.cases

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FarewellTest {
    @Test
    fun rushedFixBreaks() {
        assertFailsWith<NullPointerException> { Counter().farewell(Table(3, "돌이")) }
    }

    @Test
    fun rememberedValueIsSafe() {
        assertEquals("돌이님, 또 오세요", CarefulCounter().farewell(Table(3, "돌이")))
        assertEquals("빈 자리예요", CarefulCounter().farewell(Table(4, null)))
        assertEquals("돌이님, 또 오세요", farewell(Taken(3, "돌이")))
        assertEquals("빈 자리예요", farewell(Empty(4)))
    }
}
