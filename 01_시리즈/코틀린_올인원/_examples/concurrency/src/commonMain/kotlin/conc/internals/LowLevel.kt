// 노트: 28-04_kotlin.coroutines_저수준_API
package conc.internals

import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.Continuation
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.createCoroutine
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
import kotlin.coroutines.intrinsics.intercepted
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn
import kotlin.coroutines.resume
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine

// region later
class Later<T> {
    private var result: Result<T>? = null
    private val waiting = mutableListOf<Continuation<T>>()

    suspend fun get(): T = suspendCoroutine { continuation ->
        val ready = result
        if (ready != null) continuation.resumeWith(ready) else waiting += continuation
    }

    fun complete(value: Result<T>) {
        result = value
        waiting.forEach { it.resumeWith(value) }
        waiting.clear()
    }
}

fun <T> later(context: CoroutineContext = EmptyCoroutineContext, block: suspend () -> T): Later<T> {
    val later = Later<T>()
    block.startCoroutine(Continuation(context) { result -> later.complete(result) })
    return later
}
// endregion

// region later-use
fun dinner(): List<String> {
    val log = mutableListOf<String>()
    val oven = Pauser()
    val pizza = later { oven.pause(); "피자" }
    later { log += "${pizza.get()} 먹기" }
    log += "식탁 차리기"
    oven.resumeOnce()
    return log
}
// endregion

// region create
fun createThenStart(): List<String> {
    val log = mutableListOf<String>()
    val block: suspend () -> Unit = { log += "본문" }
    val notStarted = block.createCoroutine(Continuation(EmptyCoroutineContext) { log += "끝" })
    log += "만들기만 함"
    notStarted.resume(Unit)
    return log
}
// endregion

// region interceptor
class Noting(private val log: MutableList<String>) :
    AbstractCoroutineContextElement(ContinuationInterceptor), ContinuationInterceptor {
    override fun <T> interceptContinuation(continuation: Continuation<T>): Continuation<T> =
        Continuation(continuation.context) { result ->
            log += "[이어 실행]"
            continuation.resumeWith(result)
        }
}

fun notedTea(): List<String> {
    val log = mutableListOf<String>()
    val pauser = Pauser()
    later(Noting(log)) { makeTea(cups = 1, pauser, log) }
    pauser.resumeOnce()
    pauser.resumeOnce()
    return log
}
// endregion

// region intrinsic
class Mailbox {
    private val letters = ArrayDeque<String>()
    private var reader: Continuation<String>? = null

    suspend fun take(): String = suspendCoroutineUninterceptedOrReturn { continuation ->
        letters.removeFirstOrNull() ?: COROUTINE_SUSPENDED.also { reader = continuation.intercepted() }
    }

    fun put(letter: String) {
        val waiting = reader
        reader = null
        if (waiting != null) waiting.resume(letter) else letters.addLast(letter)
    }
}
// endregion
