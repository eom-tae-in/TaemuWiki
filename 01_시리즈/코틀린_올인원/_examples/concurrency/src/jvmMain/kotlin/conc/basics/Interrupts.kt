// 멈춰 달라는 부탁 (노트 04-07_선점형과_협력형_멀티태스킹)
package conc.basics

import kotlin.concurrent.thread

// region interrupt
fun stopPolitely(): String {
    var rounds = 0L
    var ending = ""
    val worker = thread {
        while (!Thread.currentThread().isInterrupted) rounds++
        ending = "정리하고 끝"
    }
    Thread.sleep(20)
    worker.interrupt()
    worker.join()
    return if (rounds > 0) ending else "일을 못 했어요"
}

fun ignoresRequest(): Boolean {
    var finished = false
    val worker = thread {
        val until = System.nanoTime() + 100_000_000
        while (System.nanoTime() < until) Thread.onSpinWait()
        finished = true
    }
    worker.interrupt()
    worker.join()
    return finished
}

fun wakesFromSleep(): String {
    var ending = ""
    val worker = thread {
        try {
            Thread.sleep(60_000)
        } catch (request: InterruptedException) {
            ending = "자다가 깼어요"
        }
    }
    worker.interrupt()
    worker.join()
    return ending
}
// endregion
