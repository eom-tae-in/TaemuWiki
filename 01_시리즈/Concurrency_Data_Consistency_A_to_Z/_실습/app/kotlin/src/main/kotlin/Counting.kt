import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 코루틴 100개가 1,000번씩 더해요. 코루틴이어도 여러 스레드에서 함께 돌면 갱신이 사라져요. */
suspend fun hundredTimes(dispatcher: CoroutineDispatcher, step: suspend () -> Unit) = coroutineScope {
    repeat(100) { launch(dispatcher) { repeat(1_000) { step() } } }
}

fun main() = runBlocking {
    // #region count
    var plain = 0
    hundredTimes(Dispatchers.Default) { plain++ }            // 여러 스레드에서 함께

    var guarded = 0
    val mutex = Mutex()
    hundredTimes(Dispatchers.Default) { mutex.withLock { guarded++ } }

    var confined = 0
    val oneAtATime = Dispatchers.Default.limitedParallelism(1)
    hundredTimes(oneAtATime) { confined++ }                  // 한 번에 하나만

    val atomic = AtomicInteger()
    hundredTimes(Dispatchers.Default) { atomic.incrementAndGet() }
    // #endregion
    println("그냥 더하기 %,d / Mutex %,d / limitedParallelism(1) %,d / AtomicInteger %,d".format(plain, guarded, confined, atomic.get()))

    // #region gap
    var stock = 0
    coroutineScope {
        repeat(100) {
            launch(oneAtATime) {
                val seen = stock
                delay(1)                                     // 멈추는 동안 다른 코루틴이 들어와요
                stock = seen + 1
            }
        }
    }
    // #endregion
    println("한 번에 하나여도 읽기와 쓰기 사이에서 멈추면: 100번 더해 $stock")
    check(guarded == 100_000 && confined == 100_000 && atomic.get() == 100_000 && stock < 100)
}
