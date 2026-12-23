// 스레드 만들기와 스레드마다 따로 갖는 것 (노트 04-01_프로세스와_스레드)
package conc.basics

import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.concurrent.thread

// region start
fun whoCooks(): List<String> {
    val log = ConcurrentLinkedQueue<String>()
    val worker = thread(name = "주방") { log += "${Thread.currentThread().name}: 요리" }
    worker.join()
    log += "손님에게 전달"
    return log.toList()
}
// endregion

// region stacks
fun countSteps(steps: Int): Int {
    var done = 0
    repeat(steps) { done++ }
    return done
}

fun separateStacks(): List<Int> {
    val results = IntArray(2)
    val first = thread { results[0] = countSteps(3) }
    val second = thread { results[1] = countSteps(5) }
    first.join()
    second.join()
    return results.toList()
}
// endregion

// region order
fun arrivalOrder(count: Int): List<Int> {
    val arrived = ConcurrentLinkedQueue<Int>()
    val threads = List(count) { number -> thread { arrived += number } }
    threads.forEach { it.join() }
    return arrived.toList()
}
// endregion

// region uncaught
fun accidentInKitchen(): List<String> {
    val log = ConcurrentLinkedQueue<String>()
    val worker = Thread({ error("불이 났어요") }, "주방")
    worker.setUncaughtExceptionHandler { thread, cause -> log += "${thread.name}: ${cause.message}" }
    try {
        worker.start()
        worker.join()
        log += "손님은 몰라요"
    } catch (error: IllegalStateException) {
        log += "잡았어요"
    }
    return log.toList()
}
// endregion

// region process
fun aboutThisProcess(): String {
    val process = ProcessHandle.current().pid()
    val cores = Runtime.getRuntime().availableProcessors()
    return "프로세스 $process, 코어 $cores"
}
// endregion
