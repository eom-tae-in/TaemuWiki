package chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class RoomTest {
    private val noon = Instant.parse("2026-12-25T12:00:00Z")

    // region message
    @Test
    fun showsHowLongAgo() {
        val stopped = object : Clock {
            override fun now(): Instant = noon
        }
        val message = Message("도착했어", noon - 3.minutes)
        assertEquals("도착했어 · 3분 전", line(message, stopped))
    }
    // endregion

}
