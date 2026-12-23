// 스레드 풀 (노트 04-06_스레드_풀과_스케줄링)
package conc.basics

import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.concurrent.thread

// region reuse
fun namesInPool(workers: Int, tasks: Int): Set<String> =
    Executors.newFixedThreadPool(workers).use { pool ->
        List(tasks) { pool.submit<String> { Thread.currentThread().name } }.map { it.get() }.toSet()
    }
// endregion

// region own-pool
class TinyPool(workers: Int) : AutoCloseable {
    private object Stop : () -> Unit {
        override fun invoke() = Unit
    }

    private val tasks = LinkedBlockingQueue<() -> Unit>()
    private val threads = List(workers) { index ->
        thread(name = "일꾼${index + 1}") {
            while (true) {
                val task = tasks.take()      // 일이 없으면 여기서 기다린다
                if (task === Stop) break
                task()
            }
        }
    }

    fun submit(task: () -> Unit) = tasks.put(task)

    override fun close() {
        repeat(threads.size) { tasks.put(Stop) }
        threads.forEach { it.join() }
    }
}
// endregion

// region full-queue
fun overflow(): Int {
    val pool = ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS, ArrayBlockingQueue(2))
    val gate = CountDownLatch(1)
    var rejected = 0
    repeat(5) {
        try {
            pool.execute { gate.await() }
        } catch (error: RejectedExecutionException) {
            rejected++
        }
    }
    gate.countDown()
    pool.close()
    return rejected
}
// endregion

// region starvation
fun waitInsidePool(pool: ExecutorService): String {
    val outer = pool.submit<String> {
        val inner = pool.submit<String> { "안쪽 일" }
        try {
            inner.get(200, TimeUnit.MILLISECONDS)
        } catch (error: TimeoutException) {
            "안쪽 일이 시작도 못 했어요"
        }
    }
    return outer.get()
}
// endregion
