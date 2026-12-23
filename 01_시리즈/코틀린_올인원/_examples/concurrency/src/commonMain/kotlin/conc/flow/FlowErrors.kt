// 노트: 29-06_Flow_예외_처리와_완료
package conc.flow

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import kotlin.time.Duration.Companion.milliseconds

class NetworkException(message: String) : Exception(message)

// region news
fun news(log: MutableList<String>, failAt: Int? = null): Flow<String> = flow {
    for (number in 1..3) {
        if (number == failAt) throw NetworkException("연결 끊김")
        emit("소식 $number")
    }
}.onCompletion { cause -> log += "연결 닫음(${cause?.message ?: "정상"})" }
// endregion

// region catch
suspend fun withFallback(log: MutableList<String>) {
    news(log, failAt = 2)
        .catch { e -> log += "잡음: ${e.message}"; emit("저장해 둔 소식") }
        .collect { log += it }
    log += "다음 줄"
}
// endregion

// region downstream
suspend fun brokenScreen(log: MutableList<String>) {
    news(log)
        .catch { log += "catch가 잡음" }
        .collect { if (it == "소식 2") error("화면이 깨짐") else log += it }
}

suspend fun safeScreen(log: MutableList<String>) {
    news(log)
        .onEach { if (it == "소식 2") error("화면이 깨짐") else log += it }
        .catch { log += "catch가 잡음: ${it.message}" }
        .collect()
}
// endregion

// region retry
class Flaky(private val failures: Int, private val log: MutableList<String>) {
    private var calls = 0

    val news: Flow<String> = flow {
        calls++
        log += "연결 $calls"
        emit("첫 소식")
        if (calls <= failures) throw NetworkException("연결 끊김")
        emit("둘째 소식")
    }
}

fun <T> Flow<T>.retryNetwork(times: Int): Flow<T> = retryWhen { cause, attempt ->
    if (cause !is NetworkException || attempt >= times) return@retryWhen false
    delay(100.milliseconds * (1 shl attempt.toInt()))
    true
}
// endregion

// region stubborn
fun stubborn(): Flow<String> = flow {
    try {
        emit("소식")
    } catch (_: Exception) {
        emit("저장해 둔 소식")   // 화면이 던진 예외까지 잡고 또 보내요
    }
}
// endregion
