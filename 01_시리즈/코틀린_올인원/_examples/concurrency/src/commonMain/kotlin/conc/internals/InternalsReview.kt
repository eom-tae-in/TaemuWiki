// 노트: 28-99_코루틴_내부_동작_복습
package conc.internals

import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.Continuation
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.resume
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine

// region quiz-resume
fun quizResume(): List<String> {
    val log = mutableListOf<String>()
    val pauser = Pauser()
    later {
        log += "가"
        pauser.pause()
        log += "나"
    }
    log += "다"
    pauser.resumeOnce()
    log += "라"
    return log
}
// endregion

// region quiz-sequence
fun quizSequence(): List<String> {
    val log = mutableListOf<String>()
    val numbers = sequence {
        log += "시작"
        yield(1)
        log += "하나 다음"
        yield(2)
        log += "둘 다음"
    }
    log += "합 ${numbers.take(2).sum()}"
    return log
}
// endregion

// region loop
class TinyLoop : AbstractCoroutineContextElement(ContinuationInterceptor), ContinuationInterceptor {
    private class Alarm(val time: Int, val wake: () -> Unit)

    private val ready = ArrayDeque<() -> Unit>()
    private val alarms = mutableListOf<Alarm>()
    var now = 0
        private set

    override fun <T> interceptContinuation(continuation: Continuation<T>): Continuation<T> =
        Continuation(continuation.context) { result -> ready += { continuation.resumeWith(result) } }

    suspend fun sleep(ticks: Int): Unit = suspendCoroutine { continuation ->
        alarms += Alarm(now + ticks) { continuation.resume(Unit) }
    }

    fun start(block: suspend TinyLoop.() -> Unit) =
        block.startCoroutine(this, Continuation(this) { it.getOrThrow() })

    fun run() {
        while (true) {
            while (ready.isNotEmpty()) ready.removeFirst().invoke()
            val next = alarms.minByOrNull { it.time } ?: return
            alarms -= next
            now = next.time
            next.wake()
        }
    }
}
// endregion

// region loop-use
fun breakfast(): List<String> {
    val log = mutableListOf<String>()
    val loop = TinyLoop()
    loop.start {
        log += "$now 물 올림"
        sleep(5)
        log += "$now 물 끓음"
    }
    loop.start {
        log += "$now 빵 넣음"
        sleep(3)
        log += "$now 빵 나옴"
    }
    loop.run()
    return log
}
// endregion
