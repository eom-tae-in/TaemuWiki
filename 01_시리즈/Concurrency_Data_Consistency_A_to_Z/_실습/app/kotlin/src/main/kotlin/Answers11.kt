import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit

/** 11장 연습문제의 답이 정말 맞는지 확인해요. */
fun main() = runBlocking(Dispatchers.Default) {
    // #region fixed
    var stock = 0
    val mutex = Mutex()
    coroutineScope {
        repeat(100) {
            launch {
                mutex.withLock { val seen = stock; delay(1); stock = seen + 1 }
            }
        }
    }
    // #endregion
    println("읽기부터 쓰기까지 Mutex로 묶으면: $stock")

    val again = withTimeoutOrNull(300) { mutex.withLock { mutex.withLock { "들어감" } } }
    println("쥔 Mutex를 또 잠그면: ${again ?: "0.3초가 지나도 못 들어감"}")

    // #region limit
    val partner = Semaphore(5)                       // 상대는 동시에 5건까지
    var most = 0; var inside = 0; val count = Mutex()
    coroutineScope {
        repeat(200) {
            launch {
                partner.withPermit {
                    count.withLock { inside++; most = maxOf(most, inside) }
                    delay(5)                         // 외부 호출
                    count.withLock { inside-- }
                }
            }
        }
    }
    // #endregion
    println("코루틴 200개, 허가 5개: 동시에 부른 최대 수 $most")
    check(stock == 100 && again == null && most == 5)
}
