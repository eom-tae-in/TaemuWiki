// 동시성과 병렬성 (노트 04-02_동시성과_병렬성)
package conc.basics

import java.util.concurrent.Callable
import java.util.concurrent.Executors

// region run-all
fun <T> runAll(workers: Int, tasks: List<() -> T>): List<T> =
    Executors.newFixedThreadPool(workers).use { pool ->
        pool.invokeAll(tasks.map { Callable(it) }).map { it.get() }
    }
// endregion

// region tasks
fun countPrimes(limit: Int): Int = (2..limit).count { number ->
    (2..<number).none { number % it == 0 }
}

fun askServer(): String {
    Thread.sleep(100)
    return "답"
}
// endregion
