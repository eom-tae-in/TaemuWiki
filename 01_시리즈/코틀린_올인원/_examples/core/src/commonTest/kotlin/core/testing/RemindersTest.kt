// 테스트 기초의 예제 (노트 49-01_테스트_기초)
package core.testing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

// region smallest
class ShippingFeeTest {
    @Test
    fun freeFromThirtyThousand() {
        val fee = shippingFee(30_000)

        assertEquals(0, fee)
    }

    @Test
    fun justBelowPays() {
        assertEquals(3_000, shippingFee(29_999))
    }
}
// endregion

// region doubles
class FixedClock(private val at: Instant) : Clock {
    override fun now(): Instant = at
}

class RecordingMailbox : Mailbox {
    val sent = mutableListOf<Pair<String, String>>()

    override fun send(to: String, text: String) {
        sent += to to text
    }
}

class InMemoryVisits : VisitStore {
    private val visits = mutableMapOf<String, Instant>()

    override fun lastVisit(name: String): Instant? = visits[name]

    override fun record(name: String, at: Instant) {
        visits[name] = at
    }
}
// endregion

// region reminder-test
class ReminderTest {
    private val today = Instant.parse("2026-12-23T09:00:00Z")
    private val mailbox = RecordingMailbox()
    private val reminder = Reminder(FixedClock(today), mailbox)

    @Test
    fun remindsAfterThirtyDays() {
        val reminded = reminder.remind("다온", lastVisit = today - 30.days)

        assertTrue(reminded)
        assertEquals(listOf("다온" to "30일 만이에요"), mailbox.sent)
    }

    @Test
    fun staysQuietBefore() {
        assertFalse(reminder.remind("다온", lastVisit = today - 29.days))
        assertEquals(emptyList(), mailbox.sent)
    }
}
// endregion

class ReminderExtrasTest {
    private val today = Instant.parse("2026-12-23T09:00:00Z")

    @Test
    fun pureVersion() {
        assertNull(reminderText(today - 1.days, today))
        assertEquals("40일 만이에요", reminderText(today - 40.days, today))
    }

    // region fake-test
    @Test
    fun deskRemembersVisits() {
        val visits = InMemoryVisits()

        assertEquals("처음 오셨네요", VisitDesk(visits, FixedClock(today)).checkIn("다온"))
        assertEquals("7일 만이에요", VisitDesk(visits, FixedClock(today + 7.days)).checkIn("다온"))
    }
    // endregion

    @Test
    fun hardVersionDependsOnTheRealClock() {
        assertFalse(HardToTestReminder().remind(Clock.System.now()))
    }
}
