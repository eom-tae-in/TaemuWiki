// 노트: 27-06_CoroutineExceptionHandler_동작_조건
package conc.cancel

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// region probe
/** 처리기를 단 스코프에서 start를 실행하고, 처리기가 받은 것을 돌려줘요 */
suspend fun handled(job: Job = SupervisorJob(), start: CoroutineScope.() -> Unit): List<String> {
    val received = mutableListOf<String>()
    val handler = CoroutineExceptionHandler { _, error -> received += error.message.orEmpty() }
    val scope = CoroutineScope(currentCoroutineContext() + job + handler)
    scope.start()
    delay(1_000)
    job.cancel()
    return received
}
// endregion

// region cases
suspend fun handlerCases(): Map<String, List<String>> = mapOf(
    "스코프에서 바로 launch" to handled { launch { error("고장") } },
    "launch 안의 launch" to handled { launch { launch { error("고장") } } },
    "async" to handled { async { error("고장") } },
    "취소 예외" to handled { launch { throw CancellationException("그만") } },
)
// endregion

// region child-handler
suspend fun handlerOnChild(): List<String> {
    val ignored = mutableListOf<String>()
    val childHandler = CoroutineExceptionHandler { _, error -> ignored += error.message.orEmpty() }
    val received = handled { launch { launch(childHandler) { error("고장") } } }
    return listOf("자식의 처리기 $ignored", "뿌리의 처리기 $received")
}
// endregion

// region after-cleanup
suspend fun handlerRunsLast(): List<String> {
    val log = mutableListOf<String>()
    val handler = CoroutineExceptionHandler { _, error -> log += "처리기: ${error.message}" }
    CoroutineScope(currentCoroutineContext() + SupervisorJob()).launch(handler) {
        launch {
            try { delay(1_000) } finally {
                withContext(NonCancellable) { delay(100); log += "형제 정리 끝" }
            }
        }
        launch { delay(10); log += "고장"; error("고장") }
    }.join()
    return log
}
// endregion

// region plain-job
suspend fun plainJobDies(): List<Boolean> {
    val job = Job()
    val received = handled(job) { launch { error("고장") } }
    return listOf(received == listOf("고장"), job.isCancelled)
}
// endregion

