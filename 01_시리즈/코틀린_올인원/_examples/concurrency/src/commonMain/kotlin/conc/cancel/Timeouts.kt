// 노트: 27-03_타임아웃과_자원_정리
package conc.cancel

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

// region or-null
suspend fun weather(ask: suspend () -> String): String =
    withTimeoutOrNull(2.seconds) { ask() } ?: "어제 날씨: 맑음"
// endregion

class TooSlow : Exception("2초 안에 답이 없어요")

// region as-failure
suspend fun weatherOrFail(ask: suspend () -> String): String =
    withTimeoutOrNull(2.seconds) { ask() } ?: throw TooSlow()
// endregion

// region throws
suspend fun strictWeather(ask: suspend () -> String): String = try {
    withTimeout(2.seconds) { ask() }
} catch (_: TimeoutCancellationException) {
    "시간이 다 됐어요"
}
// endregion

// region silent
suspend fun timeoutNobodyNotices(): String = coroutineScope {
    launch {
        withTimeout(10.milliseconds) { awaitCancellation() }
    }
    "아무 일도 없던 것처럼 끝나요"
}
// endregion

// region close-door
class Shop(private val log: MutableList<String>) {
    suspend fun close() {
        log += "문 닫기 시작"
        delay(100)
        log += "문 닫음"
    }
}

suspend fun forgetToClose(log: MutableList<String>) {
    val shop = Shop(log)
    try {
        awaitCancellation()
    } finally {
        shop.close()
    }
}

suspend fun closeProperly(log: MutableList<String>) {
    val shop = Shop(log)
    try {
        awaitCancellation()
    } finally {
        withContext(NonCancellable) { shop.close() }
    }
}
// endregion

// region cancel-after
suspend fun cancelAfter(millis: Long, work: suspend (MutableList<String>) -> Unit): List<String> = coroutineScope {
    val log = mutableListOf<String>()
    val job = launch { work(log) }
    delay(millis)
    job.cancel()
    job.join()
    log
}
// endregion

// region lose-cup
class Cup(private val log: MutableList<String>) : AutoCloseable {
    init { log += "컵 꺼냄" }

    override fun close() { log += "컵 넣음" }
}

suspend fun loseCup(log: MutableList<String>, afterTaking: suspend () -> Unit) {
    val cup = withContext(currentCoroutineContext()) { Cup(log).also { afterTaking() } }
    cup.use { log += "마심" }
}
// endregion

// region keep-cup
suspend fun keepCup(log: MutableList<String>, afterTaking: suspend () -> Unit) {
    var cup: Cup? = null
    try {
        withContext(currentCoroutineContext()) {
            cup = Cup(log)
            afterTaking()
        }
        log += "마심"
    } finally {
        cup?.close()
    }
}
// endregion

suspend fun cancelMyself() = currentCoroutineContext().cancel()
