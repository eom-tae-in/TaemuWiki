// 노트: 32-05_플랫폼별_메모리_모델
package conc.sharing

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.milliseconds

// region one-coroutine
suspend fun oneCoroutineManyThreads(on: CoroutineDispatcher): Int = withContext(on) {
    var steps = 0
    repeat(10_000) {
        steps++
        yield()
    }
    steps
}
// endregion

// region stop-sign
class StopSign {
    @Volatile
    var isRaised = false
        private set

    fun raise() {
        isRaised = true
    }
}

suspend fun workUntilStopped(on: CoroutineDispatcher): Boolean = withContext(on) {
    val sign = StopSign()
    val worker = launch { while (!sign.isRaised) yield() }
    delay(10.milliseconds)
    sign.raise()
    worker.join()
    sign.isRaised
}
// endregion
