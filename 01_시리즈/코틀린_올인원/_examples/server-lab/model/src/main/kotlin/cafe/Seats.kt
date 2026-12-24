package cafe

import java.util.concurrent.Executors
import kotlin.time.Duration
import kotlin.time.measureTime
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

// region virtual
val virtualThreads: CoroutineDispatcher =
    Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()

suspend fun loadOrder(id: Int, seats: CoroutineDispatcher): String =
    withContext(seats) {
        Thread.sleep(50)   // JDBC처럼 막히는 호출
        "주문 $id"
    }
// endregion

// region many
fun loadMany(count: Int, seats: CoroutineDispatcher): Duration =
    runBlocking {
        measureTime {
            List(count) { async { loadOrder(it, seats) } }.awaitAll()
        }
    }
// endregion

fun main() {
    println("코어 ${Runtime.getRuntime().availableProcessors()}개, 힙 최대 ${Runtime.getRuntime().maxMemory() / 1024 / 1024}MB")
    loadMany(10, virtualThreads)
    loadMany(10, Dispatchers.IO)
    println("Dispatchers.IO ${loadMany(200, Dispatchers.IO).inWholeMilliseconds}ms")
    println("가상 스레드    ${loadMany(200, virtualThreads).inWholeMilliseconds}ms")
}
