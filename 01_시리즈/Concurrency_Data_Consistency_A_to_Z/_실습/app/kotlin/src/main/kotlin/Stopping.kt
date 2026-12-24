import kotlinx.coroutines.*
import kotlin.time.Duration.Companion.milliseconds

/** 취소는 부탁이에요. 멈출 곳이 있어야 멈춰요. */
fun spin(ms: Long) { val end = System.nanoTime() + ms * 1_000_000; while (System.nanoTime() < end) Thread.onSpinWait() }

fun main() = runBlocking {
    suspend fun stopAfter100ms(name: String, work: suspend CoroutineScope.() -> Unit) {
        val job = launch(Dispatchers.Default, block = work)
        delay(100)
        val t = System.nanoTime()
        job.cancelAndJoin()
        val tenths = Math.round((System.nanoTime() - t) / 1e8)
        println("$name: 취소한 뒤 " + if (tenths <= 1) "0.1초 안에 끝남" else "약 ${tenths / 10.0}초 만에 끝남")
    }
    // #region stop
    stopAfter100ms("계산만 하는 반복문      ") { repeat(10) { spin(100) } }
    stopAfter100ms("ensureActive()를 넣음   ") {
        repeat(10) { ensureActive(); spin(100) }
    }
    stopAfter100ms("delay()로 쉬는 반복문   ") { repeat(10) { delay(100) } }
    stopAfter100ms("예외를 모두 삼킴        ") {
        repeat(10) {
            try { delay(100) }
            catch (e: Exception) { spin(100) }          // 취소 신호까지 잡아요
        }
    }
    // #endregion

    // #region cleanup
    val log = mutableListOf<String>()
    val rent = launch {
        try { log += "잠금 열기"; delay(1_000) }
        finally {
            runCatching { delay(10); log += "그냥 정리" }                        // 취소된 뒤라 여기서 바로 끝나요
            withContext(NonCancellable) { delay(10); log += "NonCancellable로 정리" }
        }
    }
    delay(50); rent.cancelAndJoin()
    // #endregion
    println("취소된 뒤의 정리: $log")
    val late = withTimeoutOrNull(100.milliseconds) { delay(1_000); "결과" }
    println("withTimeoutOrNull(100ms): $late")
}
