// 노트: 62-04_Default_디스패처에서의_블로킹_호출
package conc.cases

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.measureTime

// region blocking-client
/** 오래된 라이브러리예요. 답이 올 때까지 스레드를 붙잡아요 */
fun askShopBlocking(menu: String): Int {
    Thread.sleep(300)
    return menu.length * 1_500
}

suspend fun price(menu: String): Int = askShopBlocking(menu)   // suspend를 붙였으니 괜찮겠지?
// endregion

private val cart = listOf(3_000, 4_500)

// region busy-server
/** 손님들이 가격을 묻는 동안, 아무 상관 없는 덧셈이 끝나기까지 걸린 시간 */
suspend fun sumWhileAsking(customers: Int, ask: suspend (String) -> Int): Duration = coroutineScope {
    val asking = List(customers) { async(Dispatchers.Default) { ask("라떼") } }
    delay(50.milliseconds)
    val waited = measureTime { withContext(Dispatchers.Default) { cart.sum() } }
    asking.awaitAll()
    waited
}
// endregion

// region fixed
private val shopCalls = Dispatchers.IO.limitedParallelism(20)   // 가게 서버가 견디는 만큼

suspend fun priceOffDefault(menu: String): Int = withContext(shopCalls) { askShopBlocking(menu) }
// endregion

// region heartbeat
/** 자리가 하나뿐인 곳에서 일을 시키고, 그동안 다른 코루틴이 몇 번 끼어들었는지 센다 */
suspend fun heartbeatsDuring(work: suspend () -> Unit): Int = coroutineScope {
    val single = Dispatchers.Default.limitedParallelism(1)
    var beats = 0
    val heart = launch(single) { while (true) { delay(20.milliseconds); beats++ } }
    withContext(single) { work(); beats }.also { heart.cancel() }
}
// endregion

/** `jcmd <PID> Thread.print`로 들여다볼 수 있게 막힌 채로 잠시 살아 있는 프로그램 */
fun main() = runBlocking { println(sumWhileAsking(400) { price(it) }) }
