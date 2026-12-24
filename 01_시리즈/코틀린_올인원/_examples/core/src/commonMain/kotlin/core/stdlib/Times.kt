// 노트: 35-02_kotlin.time과_Duration
package core.stdlib

import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TimeMark
import kotlin.time.TimeSource

// region number
fun remindLater(after: Int): String = "$after 뒤에 알려 드려요"
// endregion

// region duration
fun remind(after: Duration): String = "$after 뒤에 알려 드려요"
// endregion

// region ticket
class DoorCode(validFor: Duration, source: TimeSource = TimeSource.Monotonic) {
    private val end: TimeMark = source.markNow() + validFor

    fun opens(): Boolean = end.hasNotPassedNow()

    fun left(): Duration = (-end.elapsedNow()).coerceAtLeast(Duration.ZERO)
}
// endregion

// region wall-clock
fun elapsedByWallClock(clock: Clock, work: () -> Unit): Duration {
    val start = clock.now()
    work()
    return clock.now() - start
}
// endregion

// region receipt
data class Receipt(val menu: String, val paidAt: Instant)

fun pay(menu: String, clock: Clock = Clock.System): Receipt = Receipt(menu, paidAt = clock.now())
// endregion

/** 정해 둔 시각을 차례로 알려 주는 시계 */
class ScriptedClock(vararg times: String) : Clock {
    private val times = times.map(Instant::parse).iterator()

    override fun now(): Instant = times.next()
}

// region parts
fun Duration.inKorean(): String = toComponents { hours, minutes, _, _ ->
    listOfNotNull("${hours}시간".takeIf { hours > 0 }, "${minutes}분".takeIf { minutes > 0 }).joinToString(" ")
}
// endregion

val shortBreak: Duration = 5.minutes + 30.seconds
