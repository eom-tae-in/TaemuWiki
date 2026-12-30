package bangeum

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class AgoTextTest {
    // region calls
    @Test
    fun readsLikeTheResult() {
        assertEquals("방금 전", 20.seconds.toAgoText())
        assertEquals("3분 전", 3.minutes.toAgoText())

        val badge = AgoFormat { style = AgoStyle.SHORT }
        assertEquals("3분", 3.minutes.toAgoText(badge))
    }
    // endregion

    @Test
    fun picksTheBiggestUnit() {
        assertEquals("5시간 전", 5.3.hours.toAgoText())
        assertEquals("2일 전", 2.days.toAgoText())
        assertEquals("20초 전", 20.seconds.toAgoText(AgoFormat { justNow = 10.seconds }))
    }

    // region failure
    @Test
    fun saysWhatWasWrong() {
        val error = assertFailsWith<IllegalArgumentException> {
            (-3).minutes.toAgoText()
        }
        assertEquals("지난 시간이 음수예요: -3m", error.message)
        assertEquals(
            "AgoFormat(justNow=1m, style=FULL)",
            AgoFormat.Default.toString(),
        )
    }
    // endregion

    // region clock
    @Test
    fun usesAStoppedClock() {
        val noon = Instant.parse("2026-12-25T12:00:00Z")
        val stopped = object : Clock {
            override fun now(): Instant = noon
        }
        val sentAt = noon - 30.minutes
        assertEquals("30분 전", sentAt.toAgoText(clock = stopped))
    }
    // endregion
}
