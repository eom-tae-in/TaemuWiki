package cafe

import kotlin.test.Test
import kotlin.test.assertEquals

class LineTest {
    // region test
    @Test
    fun tenMinutesIsLate() {
        var minute = 0
        val line = Line { minute }
        line.take(1, "라떼")
        minute = 9
        assertEquals(emptyList(), line.late())
        minute = 10
        assertEquals(listOf(1), line.late())
    }
    // endregion

    @Test
    fun servedTicketLeaves() {
        val line = Line { 0 }
        line.take(1, "라떼")
        line.take(2, "모카")
        line.serve(1)
        assertEquals(listOf(2), line.tickets.value.map { it.number })
    }
}
