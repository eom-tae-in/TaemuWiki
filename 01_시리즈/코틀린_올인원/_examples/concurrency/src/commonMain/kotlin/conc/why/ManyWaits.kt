// 기다리는 일 만 개 (노트 24-02_코루틴의_멘탈_모델)
package conc.why

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// region many
suspend fun waitTogether(count: Int): Int = coroutineScope {
    var finished = 0
    val waiting = List(count) {
        launch {
            delay(100)
            finished++
        }
    }
    waiting.forEach { it.join() }
    finished
}
// endregion
