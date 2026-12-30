// 실습: 취소와 예외 (노트 27-99_취소와_예외_복습, 안내 실습_27_취소와_예외)
package exercise.cancel

import kotlinx.coroutines.Job
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration

/** 1. 숫자를 하나씩 넘기며 matches에 맞는 첫 수를 찾는다. 계산만 하지만, 취소되면 다음 숫자로 넘어가기 전에 멈춘다 */
suspend fun findFirst(numbers: Iterable<Int>, matches: (Int) -> Boolean): Int? = TODO("1번 문제")

/**
 * 2. block을 최대 times번 시도한다. 실패하면 pause만큼 쉬고 다시 한다. 마지막까지 실패하면 마지막 예외를 던진다.
 *
 * 취소는 실패가 아니다. 다시 시도하지 않고 그대로 지나보낸다. 마지막 실패 뒤에는 쉬지 않는다.
 */
suspend fun <T> retrying(times: Int, pause: Duration, block: suspend () -> T): T = TODO("2번 문제")

interface Connection {
    suspend fun send(message: String): String

    suspend fun close()
}

/**
 * 3. 연결을 열어 message를 보내고 답을 돌려준다. limit 안에 답이 없으면 null을 돌려준다.
 *
 * 성공, 시간 초과, 예외, 바깥의 취소 가운데 무엇으로 끝나든 연결은 끝까지 닫힌다. close는 시간이 걸리는 중단 함수다.
 */
suspend fun askOnce(open: () -> Connection, message: String, limit: Duration): String? = TODO("3번 문제")

class SendFailed(message: String) : Exception(message)

data class SendReport(val sent: List<String>, val failed: List<String>)

/** 4. 주소마다 한꺼번에 보낸다. SendFailed로 실패한 주소는 failed에 모으고 나머지는 계속 보낸다. 순서는 addresses를 따른다 */
suspend fun sendAll(addresses: List<String>, send: suspend (String) -> Unit): SendReport = TODO("4번 문제")

/**
 * 5. 오래 사는 일꾼. submit한 일이 실패하면 onFailure에 알리고, 다음 일은 계속 받는다.
 *
 * 취소는 실패로 알리지 않는다. close하면 돌던 일이 멈추고 새 일은 실행되지 않는다.
 */
class Worker(context: CoroutineContext, onFailure: (Throwable) -> Unit) : AutoCloseable {
    fun submit(work: suspend () -> Unit): Job = TODO("5번 문제")

    override fun close(): Unit = TODO("5번 문제")
}
