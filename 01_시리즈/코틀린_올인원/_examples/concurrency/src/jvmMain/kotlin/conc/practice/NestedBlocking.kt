// 노트: 34-04_코루틴_안티패턴
package conc.practice

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

// region nested
class Settings(private val worker: CoroutineDispatcher) {
    suspend fun load(): String = withContext(worker) { delay(10.milliseconds); "어두운 화면" }

    /** 보통 함수처럼 보이지만 안에서 막아요 */
    fun current(): String = runBlocking { load() }
}

suspend fun openScreen(settings: Settings, worker: CoroutineDispatcher): String =
    withContext(worker) { "설정: ${settings.current()}" }
// endregion

// region shared-loop
fun sharedLoop(log: MutableList<String>) = runBlocking {
    launch { log += "바깥 자식" }
    log += "바깥 본문"
    runBlocking {
        log += "안쪽 시작"
        delay(10.milliseconds)
        log += "안쪽 끝"
    }
}
// endregion
