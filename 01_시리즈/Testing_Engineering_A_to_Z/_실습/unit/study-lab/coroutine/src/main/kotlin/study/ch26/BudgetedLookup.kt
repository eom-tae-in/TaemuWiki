package study.ch26

import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

// #region ask
/** 코루틴 판. 전체 시간은 바깥에서 한 번만 정해요. null이면 "모름"이에요. */
suspend fun askWithin(total: Duration, lookup: suspend () -> String?): String? = withTimeoutOrNull(total) {
    var pause = 100.milliseconds
    var told = lookup()
    while (told == null) {
        delay(pause)
        pause *= 2
        told = lookup()
    }
    told
}
// #endregion
