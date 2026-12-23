// 노트: 28-03_중단과_재개의_동작_원리
package conc.internals

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
import kotlin.coroutines.intrinsics.startCoroutineUninterceptedOrReturn
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine

// region tell
fun startAndTell(block: suspend () -> String): String {
    val returned = block.startCoroutineUninterceptedOrReturn(Continuation(EmptyCoroutineContext) { })
    return if (returned === COROUTINE_SUSPENDED) "멈춤" else "바로 끝: $returned"
}
// endregion

// region fast-path
class Prices(private val known: Map<String, String>, private val pauser: Pauser) {
    suspend fun of(name: String): String {
        known[name]?.let { return it }
        pauser.pause()
        return "새로 물어본 값"
    }
}

fun askTwoPrices(): List<String> {
    val prices = Prices(known = mapOf("사과" to "1000원"), Pauser())
    return listOf(startAndTell { prices.of("사과") }, startAndTell { prices.of("배") })
}
// endregion

// region nested
suspend fun visit(log: MutableList<String>, pauser: Pauser) {
    log += "방문 시작"
    log += "들은 말: ${ringBell(log, pauser)}"
}

suspend fun ringBell(log: MutableList<String>, pauser: Pauser): String {
    log += "초인종"
    pauser.pause()
    log += "문이 열림"
    return "어서 와"
}

fun visitDemo(): List<String> {
    val log = mutableListOf<String>()
    val pauser = Pauser()
    val block: suspend () -> Unit = { visit(log, pauser) }
    block.startCoroutine(Continuation(EmptyCoroutineContext) { log += "완료 콜백" })
    log += "── 바깥 ──"
    pauser.resumeOnce()
    return log
}
// endregion

// region failing
class Answer {
    private var asking: Continuation<String>? = null

    suspend fun wait(): String = suspendCoroutine { asking = it }

    fun give(value: String) = asking?.resume(value)

    fun fail(cause: Throwable) = asking?.resumeWithException(cause)
}

suspend fun politeQuestion(answer: Answer, log: MutableList<String>) {
    try {
        log += "답: ${answer.wait()}"
    } catch (e: IllegalStateException) {
        log += "못 들음: ${e.message}"
    }
}
// endregion
