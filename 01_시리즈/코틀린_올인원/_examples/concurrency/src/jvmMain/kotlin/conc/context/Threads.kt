// 노트: 26-02_디스패처와_withContext
package conc.context

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger

// region shrink
/** 계산이 100ms 걸린다고 해요. 어느 스레드에서 했는지 돌려줘요 */
fun shrinkPhoto(): String {
    Thread.sleep(100)
    return Thread.currentThread().name.substringBefore(" @").replace(Regex("-worker-\\d+"), "")
}
// endregion

// region on-screen
fun shrinkOnScreen(log: MutableList<String>) = runBlocking {
    launch {
        log += "사진: 줄이기 시작"
        val where = shrinkPhoto()
        log += "사진: ${where}에서 줄임"
    }
    launch {
        log += "단추: 눌림"
    }
}
// endregion

// region off-screen
fun shrinkOffScreen(log: MutableList<String>) = runBlocking {
    launch {
        log += "사진: 줄이기 시작"
        val where = withContext(Dispatchers.Default) { shrinkPhoto() }
        log += "사진: ${where}에서 줄임"
    }
    launch {
        log += "단추: 눌림"
    }
}
// endregion

// region how-many
suspend fun mostAtOnce(dispatcher: CoroutineDispatcher, tasks: Int = 300): Int {
    val running = AtomicInteger()
    val most = AtomicInteger()
    withContext(dispatcher) {
        repeat(tasks) {
            launch {
                most.accumulateAndGet(running.incrementAndGet(), ::maxOf)
                Thread.sleep(20)
                running.decrementAndGet()
            }
        }
    }
    return most.get()
}
// endregion

// region unconfined
suspend fun unconfinedJumps(): List<String> = coroutineScope {
    val log = mutableListOf<String>()
    launch(Dispatchers.Unconfined) {
        log += "멈추기 전: ${Thread.currentThread().name.substringBefore(" @")}"
        delay(10)
        log += "멈춘 뒤: ${Thread.currentThread().name.substringBefore(" @")}"
    }.join()
    log
}
// endregion
