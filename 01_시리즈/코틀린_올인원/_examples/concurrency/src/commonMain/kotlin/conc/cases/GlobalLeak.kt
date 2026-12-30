// 노트: 62-05_GlobalScope로_인한_코루틴_누수
@file:OptIn(DelicateCoroutinesApi::class)

package conc.cases

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.concurrent.Volatile
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.fetchAndIncrement
import kotlin.time.Duration.Companion.milliseconds

/** 주문 상태를 물어볼 수 있는 가게. 몇 번 물어봤는지 센다 */
@OptIn(ExperimentalAtomicApi::class)
class Shop {
    private val count = AtomicInt(0)
    val asked: Int get() = count.load()

    @Volatile var closed = false

    fun orderStatus(): String = "커피 내리는 중 ${count.fetchAndIncrement()}"
}

interface OrderBoard {
    fun open()
    fun close()
}

// region leak
class LeakyBoard(private val shop: Shop) : OrderBoard {
    private var status = ""

    override fun open() {
        GlobalScope.launch {
            while (!shop.closed) { status = shop.orderStatus(); delay(20.milliseconds) }
        }
    }

    override fun close() { status = "" }   // 화면만 지우고 묻는 일은 못 멈춘다
}
// endregion

// region fixed
class Board(private val shop: Shop) : OrderBoard {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var status = ""

    override fun open() {
        scope.launch {
            while (isActive) { status = shop.orderStatus(); delay(20.milliseconds) }
        }
    }

    override fun close() = scope.cancel()
}
// endregion

// region count
/** 화면을 여러 번 열고 닫은 뒤, 아무 화면도 없는 200ms 동안 가게에 몇 번 묻는지 */
suspend fun askedAfterClosing(times: Int, newBoard: (Shop) -> OrderBoard): Int {
    val shop = Shop()
    repeat(times) { newBoard(shop).apply { open(); close() } }
    delay(50.milliseconds)
    val before = shop.asked
    delay(200.milliseconds)
    return (shop.asked - before).also { shop.closed = true }
}
// endregion
