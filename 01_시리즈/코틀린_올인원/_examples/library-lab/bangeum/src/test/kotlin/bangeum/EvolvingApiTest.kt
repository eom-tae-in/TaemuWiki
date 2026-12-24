package bangeum

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class EvolvingApiTest {
    @Test
    fun usesWordsWithoutOptIn() {
        assertEquals("3m ago", 3.minutes.toAgoText(EnglishWords))
        assertEquals("just now", 5.seconds.toAgoText(EnglishWords))
    }

    // region opt-in-test
    @OptIn(ExperimentalAgoApi::class)
    @Test
    fun roundsLongTimes() {
        val elapsed = 2.hours + 40.minutes
        assertEquals("약 3시간 전", elapsed.toRoundedAgoText())
        assertEquals("3분 전", 3.minutes.toRoundedAgoText())
    }
    // endregion

    // region replacement
    @Suppress("DEPRECATION")
    @Test
    fun replacementGivesTheSameAnswer() {
        for (seconds in listOf(0L, 59, 60, 180, 7_200, 172_800)) {
            assertEquals(agoText(seconds), seconds.seconds.toAgoText())
        }
    }
    // endregion
}
