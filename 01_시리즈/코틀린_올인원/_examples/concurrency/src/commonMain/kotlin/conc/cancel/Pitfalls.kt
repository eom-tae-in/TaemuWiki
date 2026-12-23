// 노트: 27-07_코루틴_취소의_함정
package conc.cancel

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// region run-catching
suspend fun swallowedByRunCatching(): List<String> = coroutineScope {
    val log = mutableListOf<String>()
    val job = launch {
        val result = runCatching { delay(1_000); "내용" }
        log += "화면 고치기: ${result.getOrDefault("기본값")}"
    }
    delay(100)
    job.cancel()
    job.join()
    log
}
// endregion

// region safe-catching
suspend fun <T> catchingFailures(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}
// endregion

// region safe-run
suspend fun passedOn(): List<String> = coroutineScope {
    val log = mutableListOf<String>()
    val job = launch {
        val result = catchingFailures { delay(1_000); "내용" }
        log += "화면 고치기: ${result.getOrDefault("기본값")}"
    }
    delay(100)
    job.cancel()
    job.join()
    log
}
// endregion
