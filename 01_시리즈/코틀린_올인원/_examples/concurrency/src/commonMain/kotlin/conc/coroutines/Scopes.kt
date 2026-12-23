// 코루틴 스코프와 수명 (노트 25-03_CoroutineScope와_수명)
package conc.coroutines

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.coroutines.CoroutineContext

// region screen
class ClockScreen(context: CoroutineContext, private val log: MutableList<String>) : AutoCloseable {
    private val scope = CoroutineScope(context + SupervisorJob())

    fun open() {
        scope.launch {
            var seconds = 0
            while (true) {
                delay(1000)
                seconds++
                log += "$seconds 초"
            }
        }
    }

    override fun close() {
        scope.cancel()
        log += "화면 닫힘"
    }
}
// endregion

// region leaky
class LeakyClock(private val scope: CoroutineScope, private val log: MutableList<String>) {
    fun open() {
        scope.launch {
            while (true) {
                delay(1000)
                log += "째깍"
            }
        }
    }

    fun close() {
        log += "화면 닫힘"
    }
}
// endregion

// region global
@OptIn(DelicateCoroutinesApi::class)
fun globalScopeHasNoJob(): Boolean = GlobalScope.coroutineContext[Job] == null
// endregion

// region two-shapes
suspend fun refresh(log: MutableList<String>) {
    delay(100)
    log += "새로 고침 끝"
}

fun CoroutineScope.refreshInBackground(log: MutableList<String>): Job = launch {
    refresh(log)
}
// endregion

// region compare-shapes
suspend fun compareShapes(scope: CoroutineScope): List<String> {
    val log = mutableListOf<String>()
    refresh(log)
    log += "refresh 다음 줄"
    val job = scope.refreshInBackground(log)
    log += "refreshInBackground 다음 줄"
    job.join()
    return log
}
// endregion
