// 공유 상태와 경쟁 조건 (노트 04-05_공유_상태와_경쟁_조건)
package conc.basics

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.thread

// region unsafe
class VisitorCounter {
    var value = 0
        private set

    fun increment() {
        value++
    }
}

fun countWithThreads(threads: Int, times: Int): Int {
    val counter = VisitorCounter()
    val workers = List(threads) { thread { repeat(times) { counter.increment() } } }
    workers.forEach { it.join() }
    return counter.value
}
// endregion

// region interleaving
fun forcedLostUpdate(): Int {
    var stock = 10
    val bothRead = CountDownLatch(2)
    val clerks = List(2) {
        thread {
            val seen = stock
            bothRead.countDown()
            bothRead.await()
            stock = seen - 1
        }
    }
    clerks.forEach { it.join() }
    return stock
}
// endregion

// region safe
class LockedCounter {
    private val lock = Any()
    private var count = 0

    val value: Int get() = synchronized(lock) { count }

    fun increment() = synchronized(lock) { count++ }
}

class AtomicCounter {
    private val count = AtomicInteger()

    val value: Int get() = count.get()

    fun increment() = count.incrementAndGet()
}
// endregion

// region confined
fun countSeparately(threads: Int, times: Int): Int {
    val parts = IntArray(threads)
    val workers = List(threads) { index ->
        thread {
            var mine = 0
            repeat(times) { mine++ }
            parts[index] = mine
        }
    }
    workers.forEach { it.join() }
    return parts.sum()
}
// endregion

// region check-then-act
class TicketOffice(private var left: Int) {
    private val lock = Any()

    fun sellUnsafely(): Boolean {
        if (left == 0) return false
        left--
        return true
    }

    fun sell(): Boolean = synchronized(lock) {
        if (left == 0) return false
        left--
        true
    }
}
// endregion

// region volatile
class Worker {
    @Volatile
    private var running = true

    fun start(): Thread = thread {
        while (running) Thread.onSpinWait()
    }

    fun stop() {
        running = false
    }
}
// endregion

// region deadlock
class Account(var money: Int) {
    val lock = ReentrantLock()
}

fun transferCarelessly(from: Account, to: Account, amount: Int, holding: CountDownLatch): Boolean {
    from.lock.lock()
    try {
        holding.countDown()
        holding.await()
        if (!to.lock.tryLock(200, TimeUnit.MILLISECONDS)) return false
        try {
            from.money -= amount
            to.money += amount
            return true
        } finally {
            to.lock.unlock()
        }
    } finally {
        from.lock.unlock()
    }
}
// endregion

// region lock-order
class NumberedAccount(val id: Int, var money: Int) {
    val lock = Any()
}

fun transfer(from: NumberedAccount, to: NumberedAccount, amount: Int) {
    val (first, second) = if (from.id < to.id) from to to else to to from
    synchronized(first.lock) {
        synchronized(second.lock) {
            from.money -= amount
            to.money += amount
        }
    }
}
// endregion
