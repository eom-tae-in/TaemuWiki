// 노트: 34-03_블로킹_코드와_입출력_다루기
package conc.practice

import conc.context.mostAtOnce
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration
import kotlin.time.measureTime

// region old-stock
/** 고칠 수 없는 옛 라이브러리예요. 답이 올 때까지 스레드를 붙잡아요 */
class OldStock {
    fun count(menu: String): Int {
        Thread.sleep(100)
        return menu.length * 10
    }
}
// endregion

// region wrap
/** 연결이 네 개뿐이라 네 명까지만 동시에 물어봐요 */
class Stock(
    private val old: OldStock,
    private val worker: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(4),
) {
    suspend fun count(menu: String): Int = withContext(worker) { old.count(menu) }
}
// endregion

// region starve
/** 스레드 둘짜리 계산실에서 짧은 계산이 얼마나 기다리는지 재요 */
suspend fun waitForTurn(blockingPlace: CoroutineDispatcher?): Duration = coroutineScope {
    val office = Dispatchers.Default.limitedParallelism(2)
    repeat(2) {
        launch(blockingPlace ?: office) { Thread.sleep(200) }
    }
    measureTime { async(office) { 1 + 1 }.await() }
}
// endregion

// region virtual
/** 막히는 일마다 가상 스레드를 하나씩 줘요 */
val virtualThreads: CoroutineDispatcher =
    Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()
// endregion

// region elastic
suspend fun atOnce(): Map<String, Int> = mapOf(
    "IO" to mostAtOnce(Dispatchers.IO, tasks = 300),
    "IO.limitedParallelism(100)" to mostAtOnce(Dispatchers.IO.limitedParallelism(100), tasks = 300),
    "가상 스레드" to mostAtOnce(virtualThreads, tasks = 300),
)
// endregion

/** 저마다 자기 자물쇠를 쥔 채로 막혀요. JDK 21에서는 아래의 진짜 스레드까지 붙잡아요 */
suspend fun mostPinned(tasks: Int = 100): Int {
    val running = AtomicInteger()
    val most = AtomicInteger()
    withContext(virtualThreads) {
        repeat(tasks) {
            launch {
                synchronized(Any()) {
                    most.accumulateAndGet(running.incrementAndGet(), ::maxOf)
                    Thread.sleep(20)
                    running.decrementAndGet()
                }
            }
        }
    }
    return most.get()
}
