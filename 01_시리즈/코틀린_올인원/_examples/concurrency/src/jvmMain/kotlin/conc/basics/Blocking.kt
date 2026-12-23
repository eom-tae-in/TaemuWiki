// 블로킹과 논블로킹, 동기와 비동기 (노트 04-03_블로킹·논블로킹과_동기·비동기)
package conc.basics

import java.util.concurrent.CompletableFuture
import java.util.concurrent.LinkedBlockingQueue
import kotlin.concurrent.thread

// region blocked
fun stateWhileWaiting(): Thread.State {
    val counter = LinkedBlockingQueue<String>()
    val customer = thread { counter.take() }
    while (customer.state != Thread.State.WAITING) Thread.onSpinWait()
    val state = customer.state
    counter.put("커피")
    customer.join()
    return state
}
// endregion

// region bakery
class Bakery {
    private val shelf = LinkedBlockingQueue<String>()

    fun startBaking(bread: String, millis: Long) {
        thread {
            Thread.sleep(millis)
            shelf.put(bread)
        }
    }

    fun waitForBread(): String = shelf.take()

    fun breadIfReady(): String? = shelf.poll()

    fun whenReady(callback: (String) -> Unit) {
        thread { callback(shelf.take()) }
    }
}
// endregion

// region four-ways
fun syncBlocking(bakery: Bakery): List<String> {
    val bread = bakery.waitForBread()
    return listOf("$bread 받음", "집으로")
}

fun syncNonBlocking(bakery: Bakery): List<String> {
    val log = mutableListOf<String>()
    var bread = bakery.breadIfReady()
    while (bread == null) {
        if (log.isEmpty()) log += "아직이래서 책 읽기"
        Thread.sleep(5)
        bread = bakery.breadIfReady()
    }
    log += "$bread 받음"
    return log
}

fun asyncNonBlocking(bakery: Bakery): CompletableFuture<List<String>> {
    val log = mutableListOf<String>()
    val finished = CompletableFuture<List<String>>()
    bakery.whenReady { bread ->
        log += "$bread 받음"
        finished.complete(log)
    }
    return finished
}

fun asyncBlocking(bakery: Bakery): List<String> {
    val called = asyncNonBlocking(bakery)
    return called.get()
}
// endregion
