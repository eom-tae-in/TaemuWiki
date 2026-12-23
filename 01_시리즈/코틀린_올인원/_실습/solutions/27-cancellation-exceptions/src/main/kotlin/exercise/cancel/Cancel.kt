// 정답: 취소와 예외
package exercise.cancel

import kotlinx.coroutines.CancellationException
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
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration

/** 1. 숫자를 하나씩 넘기며 matches에 맞는 첫 수를 찾는다. 계산만 하지만, 취소되면 다음 숫자로 넘어가기 전에 멈춘다 */
suspend fun findFirst(numbers: Iterable<Int>, matches: (Int) -> Boolean): Int? {
    for (number in numbers) {
        yield()
        if (matches(number)) return number
    }
    return null
}

/**
 * 2. block을 최대 times번 시도한다. 실패하면 pause만큼 쉬고 다시 한다. 마지막까지 실패하면 마지막 예외를 던진다.
 *
 * 취소는 실패가 아니다. 다시 시도하지 않고 그대로 지나보낸다. 마지막 실패 뒤에는 쉬지 않는다.
 */
suspend fun <T> retrying(times: Int, pause: Duration, block: suspend () -> T): T {
    repeat(times - 1) {
        try {
            return block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            delay(pause)
        }
    }
    return block()
}

interface Connection {
    suspend fun send(message: String): String

    suspend fun close()
}

/**
 * 3. 연결을 열어 message를 보내고 답을 돌려준다. limit 안에 답이 없으면 null을 돌려준다.
 *
 * 성공, 시간 초과, 예외, 바깥의 취소 가운데 무엇으로 끝나든 연결은 끝까지 닫힌다. close는 시간이 걸리는 중단 함수다.
 */
suspend fun askOnce(open: () -> Connection, message: String, limit: Duration): String? {
    val connection = open()
    return try {
        withTimeoutOrNull(limit) { connection.send(message) }
    } finally {
        withContext(NonCancellable) { connection.close() }
    }
}

class SendFailed(message: String) : Exception(message)

data class SendReport(val sent: List<String>, val failed: List<String>)

/** 4. 주소마다 한꺼번에 보낸다. SendFailed로 실패한 주소는 failed에 모으고 나머지는 계속 보낸다. 순서는 addresses를 따른다 */
suspend fun sendAll(addresses: List<String>, send: suspend (String) -> Unit): SendReport = coroutineScope {
    val results = addresses.map { address -> async { address to trySend(address, send) } }.awaitAll()
    val (sent, failed) = results.partition { (_, succeeded) -> succeeded }
    SendReport(sent.map { it.first }, failed.map { it.first })
}

private suspend fun trySend(address: String, send: suspend (String) -> Unit): Boolean = try {
    send(address)
    true
} catch (_: SendFailed) {
    false
}

/**
 * 5. 오래 사는 일꾼. submit한 일이 실패하면 onFailure에 알리고, 다음 일은 계속 받는다.
 *
 * 취소는 실패로 알리지 않는다. close하면 돌던 일이 멈추고 새 일은 실행되지 않는다.
 */
class Worker(context: CoroutineContext, onFailure: (Throwable) -> Unit) : AutoCloseable {
    private val handler = CoroutineExceptionHandler { _, error -> onFailure(error) }
    private val scope = CoroutineScope(context + SupervisorJob() + handler)

    fun submit(work: suspend () -> Unit): Job = scope.launch { work() }

    override fun close() = scope.cancel()
}
