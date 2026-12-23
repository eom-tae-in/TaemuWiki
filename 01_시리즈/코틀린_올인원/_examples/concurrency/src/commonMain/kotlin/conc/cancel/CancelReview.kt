// 노트: 27-99_취소와_예외_복습
package conc.cancel

import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

// region quiz-cancel
suspend fun quizCancel(): List<String> = coroutineScope {
    val log = mutableListOf<String>()
    val job = launch {
        try {
            log += "가"
            delay(100)
            log += "나"
        } catch (_: Exception) {
            log += "다"
        }
        log += "라"
        delay(10)
        log += "마"
    }
    delay(50)
    job.cancel()
    job.join()
    log
}
// endregion

// region quiz-supervisor
suspend fun quizSupervisor(): List<String> {
    val log = mutableListOf<String>()
    supervisorScope {
        val price = async<Int> { delay(10); error("가격 없음") }
        launch { delay(30); log += "사진" }
        log += try { "가격 ${price.await()}" } catch (e: IllegalStateException) { "${e.message}" }
    }
    log += "끝"
    return log
}
// endregion

// region quiz-timeout
suspend fun quizTimeout(): String {
    val answer = withTimeoutOrNull(100.milliseconds) {
        val inner = withTimeoutOrNull(30.milliseconds) { delay(50); "가" } ?: "나"
        delay(60)
        inner
    }
    return answer ?: "다"
}
// endregion

// region download-types
class ConnectionLost : Exception("연결이 끊겼어요")

sealed interface Download {
    data class Done(val name: String, val size: Int) : Download

    data class Failed(val name: String, val reason: String) : Download
}

interface Storage {
    suspend fun fetch(name: String): Int

    suspend fun removeTemporary(name: String)
}
// endregion

// region download-one
suspend fun downloadOne(storage: Storage, name: String): Download {
    repeat(2) {
        try {
            val size = withTimeoutOrNull(1.seconds) { storage.fetch(name) }
                ?: return Download.Failed(name, "너무 오래 걸려요")
            return Download.Done(name, size)
        } catch (_: ConnectionLost) {
            delay(100)
        } finally {
            withContext(NonCancellable) { storage.removeTemporary(name) }
        }
    }
    return Download.Failed(name, "연결이 끊겼어요")
}
// endregion

// region download-center
class DownloadCenter(
    private val storage: Storage,
    context: CoroutineContext,
    private val report: (String) -> Unit,
) : AutoCloseable {
    private val handler = CoroutineExceptionHandler { _, error -> report("놓친 예외: ${error.message}") }
    private val scope = CoroutineScope(context + SupervisorJob() + handler)

    fun start(names: List<String>): Job = scope.launch {
        val results = coroutineScope {
            names.map { name -> async { downloadOne(storage, name) } }.awaitAll()
        }
        results.forEach { result ->
            when (result) {
                is Download.Done -> report("${result.name} ${result.size}MB")
                is Download.Failed -> report("${result.name} 실패: ${result.reason}")
            }
        }
    }

    override fun close() = scope.cancel()
}
// endregion
