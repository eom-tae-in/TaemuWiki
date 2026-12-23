// 노트: 33-01_runTest와_가상_시간
package conc.testing

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration

// region retry
class Offline : Exception("연결이 끊겼어요")

/** 연결이 끊기면 기다렸다가 다시 한다. 기다리는 시간은 두 배씩 늘어난다 */
suspend fun <T> retrying(times: Int, firstWait: Duration, action: suspend () -> T): T {
    var wait = firstWait
    repeat(times - 1) {
        try {
            return action()
        } catch (_: Offline) {
            delay(wait)
            wait *= 2
        }
    }
    return action()
}
// endregion

// region save-every
/** period마다 저장한다. 스코프가 취소될 때까지 끝나지 않는다 */
fun CoroutineScope.saveEvery(period: Duration, save: suspend () -> Unit): Job = launch {
    while (true) {
        delay(period)
        save()
    }
}
// endregion
