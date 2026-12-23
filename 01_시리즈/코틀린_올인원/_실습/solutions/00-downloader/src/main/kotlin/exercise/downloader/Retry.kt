package exercise.downloader

import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** 시간 안에 답이 없으면 IOException으로 바꾼다. 그래야 끊긴 것과 똑같이 다시 해 볼 수 있다 */
internal suspend fun <T : Any> withDeadline(timeout: Duration, request: suspend () -> T): T =
    withTimeoutOrNull(timeout) { request() } ?: throw IOException("${timeout.inWholeSeconds}초 동안 답이 없어요")

/** IOException이면 1초, 2초, 4초…를 쉬며 [retries]번까지 다시 해 본다. 다른 실패는 그대로 내보낸다 */
internal suspend fun <T> withRetry(retries: Int, request: suspend () -> T): T {
    var pause = 1.seconds
    repeat(retries) {
        try {
            return request()
        } catch (broken: IOException) {
            delay(pause)
            pause *= 2
        }
    }
    return request()
}
