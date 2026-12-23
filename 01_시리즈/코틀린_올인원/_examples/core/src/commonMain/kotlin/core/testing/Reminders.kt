// 테스트하기 좋은 설계 (노트 49-01_테스트_기초)
package core.testing

import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

// region hard
class HardToTestReminder {
    fun remind(lastVisit: Instant): Boolean {
        val away = Clock.System.now() - lastVisit
        if (away < 30.days) return false
        println("오랜만이에요!")
        return true
    }
}
// endregion

// region easy
fun interface Mailbox {
    fun send(to: String, text: String)
}

class Reminder(private val clock: Clock, private val mailbox: Mailbox) {
    fun remind(name: String, lastVisit: Instant): Boolean {
        val away = clock.now() - lastVisit
        if (away < 30.days) return false
        mailbox.send(name, "${away.inWholeDays}일 만이에요")
        return true
    }
}
// endregion

// region pure
fun reminderText(lastVisit: Instant, now: Instant): String? {
    val away = now - lastVisit
    return if (away < 30.days) null else "${away.inWholeDays}일 만이에요"
}
// endregion

// region store
interface VisitStore {
    fun lastVisit(name: String): Instant?

    fun record(name: String, at: Instant)
}

class VisitDesk(private val store: VisitStore, private val clock: Clock) {
    fun checkIn(name: String): String {
        val before = store.lastVisit(name)
        val now = clock.now()
        store.record(name, now)
        return if (before == null) "처음 오셨네요" else "${(now - before).inWholeDays}일 만이에요"
    }
}
// endregion

// region fee
fun shippingFee(total: Int): Int = if (total >= 30_000) 0 else 3_000
// endregion
