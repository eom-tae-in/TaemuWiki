// 빵집의 선반 — 용량에 따라 굽는 쪽이 언제 멈추는지 (V26의 장면)
package conc.channels

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

// region bakery
suspend fun bakery(capacity: Int, log: MutableList<String>) = coroutineScope {
    val shelf = Channel<Int>(capacity)
    launch {
        for (number in 1..4) {
            delay(100.milliseconds)
            log += "구움 $number"
            shelf.send(number)
            log += "올림 $number"
        }
        shelf.close()
    }
    for (number in shelf) {
        log += "포장 $number"
        delay(250.milliseconds)
    }
    log += "마감"
}
// endregion
