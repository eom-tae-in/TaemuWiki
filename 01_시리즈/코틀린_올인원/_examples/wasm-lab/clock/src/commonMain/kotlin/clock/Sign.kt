package clock

import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

// region common
/** 문 앞의 팻말. 9시부터 18시까지 연다 (한국 시각) */
fun signAt(now: Instant): String {
    val hour = ((now + 9.hours).epochSeconds / 3_600 % 24).toInt()
    val sign = if (hour in 9..<18) "열었어요" else "닫았어요"
    return "$sign ($hour 시)"
}
// endregion
