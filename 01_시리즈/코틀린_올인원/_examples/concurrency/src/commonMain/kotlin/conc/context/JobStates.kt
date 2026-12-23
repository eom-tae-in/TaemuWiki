// 노트: 26-03_Job_수명_주기
package conc.context

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext

// region flags
fun Job.flags(): String = buildString {
    append(if (isActive) "활성 " else "- ")
    append(if (isCompleted) "완료 " else "- ")
    append(if (isCancelled) "취소" else "-")
}
// endregion

// region happy-path
suspend fun happyPath(): List<String> = coroutineScope {
    val job = launch(start = CoroutineStart.LAZY) {
        launch { delay(200) }
        delay(100)
    }
    val seen = mutableListOf("만든 직후: ${job.flags()}")
    job.start()
    seen += "시작한 뒤: ${job.flags()}"
    delay(150)
    seen += "본문은 끝, 자식은 남음: ${job.flags()}"
    job.join()
    seen += "다 끝남: ${job.flags()}"
    seen
}
// endregion

// region cancel-path
suspend fun cancelPath(): List<String> = coroutineScope {
    val job = launch {
        try {
            delay(1_000)
        } finally {
            withContext(NonCancellable) { delay(100) }
        }
    }
    delay(50)
    job.cancel()
    val seen = mutableListOf("취소를 부탁한 뒤: ${job.flags()}")
    job.join()
    seen += "정리까지 끝남: ${job.flags()}"
    seen
}
// endregion

// region causes
suspend fun completionCauses(): List<String> = supervisorScope {
    val log = mutableListOf<String>()
    fun Job.report(name: String) = invokeOnCompletion { cause ->
        log += "$name: ${cause?.let { it::class.simpleName } ?: "문제없음"}"
    }
    val fine = launch { delay(10) }
    val cancelled = launch { delay(1_000) }
    val failed = async<Int> { error("고장") }
    fine.report("성공")
    cancelled.report("취소")
    failed.report("실패")
    delay(50)
    cancelled.cancel()
    log
}
// endregion

// region join-or-await
suspend fun joinOrAwait(): List<String> = supervisorScope {
    val failed = async<Int> { error("고장") }
    failed.join()
    val afterJoin = "join: 끝났다는 것만 알아요 (${failed.flags()})"
    val afterAwait = try {
        "await: ${failed.await()}"
    } catch (e: IllegalStateException) {
        "await: ${e.message}"
    }
    listOf(afterJoin, afterAwait)
}
// endregion

// region doorbell
suspend fun doorbell(): List<String> = coroutineScope {
    val log = mutableListOf<String>()
    val visitor = CompletableDeferred<String>()
    repeat(2) { who ->
        launch { log += "$who 번 방: ${visitor.await()} 손님이 왔어요" }
    }
    delay(100)
    log += "초인종"
    log += "처음 누름: ${visitor.complete("하늘")}"
    log += "또 누름: ${visitor.complete("바다")}"
    log
}
// endregion
