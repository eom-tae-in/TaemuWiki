package cafe

import java.util.concurrent.Executors
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.time.Duration
import kotlin.time.measureTime

// region pinning
class Counter {
    private val lock = ReentrantLock()

    @Synchronized
    fun waitInSynchronized() = Thread.sleep(50)

    fun waitInLock() = lock.withLock { Thread.sleep(50) }
}
// endregion

// region run
/** 저마다 다른 [Counter]를 쓰니 서로 기다릴 까닭이 없다. */
fun hundredAtOnce(work: Counter.() -> Unit): Duration = measureTime {
    Executors.newVirtualThreadPerTaskExecutor().use { threads ->
        repeat(100) { threads.submit { Counter().work() } }
    }
}
// endregion

fun main() {
    println("JDK ${Runtime.version().feature()}, 코어 ${Runtime.getRuntime().availableProcessors()}개")
    hundredAtOnce { waitInLock() }
    println("synchronized  ${hundredAtOnce { waitInSynchronized() }.inWholeMilliseconds}ms")
    println("ReentrantLock ${hundredAtOnce { waitInLock() }.inWholeMilliseconds}ms")
}
