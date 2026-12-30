package libs

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VisitorCounterTest {
    @Test
    fun countsAndNeverGoesBelowZero() {
        val counter = VisitorCounter()
        counter.leave()
        assertEquals(1, counter.enter())
        assertEquals(1, StandardCounter().enter())
    }

    @Test
    fun seatsStopAtTheLimit() {
        val seats = SeatMap(limit = 2)
        assertTrue(seats.sit())
        assertTrue(seats.sit())
        assertFalse(seats.sit())
        assertEquals(2, seats.taken)
    }
}
