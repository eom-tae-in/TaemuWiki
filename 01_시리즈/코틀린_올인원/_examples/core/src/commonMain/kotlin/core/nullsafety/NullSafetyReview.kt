// 노트: 11-99_null_안전성_복습
package core.nullsafety

// region quiz-chain
fun quizChain(order: Order?): String {
    val length = order?.customer?.name?.length ?: -1
    return if (length > 0) "길이 $length" else "이름 없음"
}
// endregion

// region quiz-types
class Memo(val title: String, val body: String?)

fun quizTypes(memos: List<Memo>?): Int {
    val a = memos?.firstOrNull()
    val b = a?.title
    val c = a?.body ?: ""
    val d = memos.orEmpty().mapNotNull { it.body }
    return (b?.length ?: 0) + c.length + d.size
}
// endregion

// region quiz-lazy
class Clock(private val read: () -> Int) {
    val byLazy: Int by lazy { read() }
    val byGetter: Int get() = read()
}

fun quizLazy(): List<Int> {
    var now = 0
    val clock = Clock { now += 1; now }
    return listOf(clock.byLazy, clock.byGetter, clock.byLazy, clock.byGetter)
}
// endregion

// region reminder
class Visit(val petName: String, val ownerPhone: String?, val nextDate: String?)

sealed interface Reminder {
    data class Send(val phone: String, val text: String) : Reminder
    data class Skip(val reason: String) : Reminder
}

fun reminderFor(visit: Visit): Reminder {
    val date = visit.nextDate ?: return Reminder.Skip("다음 예약 없음")
    val phone = visit.ownerPhone?.filter { it.isDigit() }?.takeIf { it.length >= 10 }
        ?: return Reminder.Skip("연락처 확인 필요")
    return Reminder.Send(phone, "${visit.petName}의 다음 진료는 ${date}이에요")
}

fun summarize(visits: List<Visit>?): String {
    val reminders = visits.orEmpty().map { reminderFor(it) }
    val skipped = reminders.filterIsInstance<Reminder.Skip>()
    return "보냄 ${reminders.size - skipped.size}건, 건너뜀 ${skipped.size}건"
}
// endregion
