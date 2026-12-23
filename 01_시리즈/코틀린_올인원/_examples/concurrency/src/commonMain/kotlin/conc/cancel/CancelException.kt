// 노트: 27-02_CancellationException_다루기
package conc.cancel

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

class ServerBusy : Exception("서버가 바빠요")

// region swallow
suspend fun retrySwallowing(log: MutableList<String>, fetch: suspend () -> String): String? {
    repeat(3) { attempt ->
        try {
            return fetch()
        } catch (e: Exception) {
            log += "${attempt + 1}번째 실패: ${e.message}"
        }
    }
    return null
}
// endregion

// region pass-on
suspend fun retry(log: MutableList<String>, fetch: suspend () -> String): String? {
    repeat(3) { attempt ->
        try {
            return fetch()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log += "${attempt + 1}번째 실패: ${e.message}"
        }
    }
    return null
}
// endregion

// region leave-screen
suspend fun leaveDuring(work: suspend (MutableList<String>, suspend () -> String) -> String?): List<String> = coroutineScope {
    val log = mutableListOf<String>()
    val job = launch {
        val result = work(log) { delay(1_000); "내용" }
        log += "화면 고치기: $result"
    }
    delay(100)
    job.cancel(CancellationException("화면을 떠났어요"))
    job.join()
    log
}
// endregion

// region whose
suspend fun waitFor(friend: Deferred<String>): String = try {
    friend.await()
} catch (_: CancellationException) {
    currentCoroutineContext().ensureActive()
    "친구가 그만뒀어요"
}
// endregion

// region friend-stops
suspend fun friendStops(): String = coroutineScope {
    val friend = async { delay(1_000); "다 했어요" }
    launch { delay(100); friend.cancel() }
    waitFor(friend)
}
// endregion

// region silent-end
suspend fun quietExit(): List<String> = coroutineScope {
    val log = mutableListOf<String>()
    launch {
        log += "일하는 중"
        throw CancellationException("그만할래요")
    }
    launch { delay(100); log += "형제는 계속" }.join()
    log
}
// endregion
