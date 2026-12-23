// 노트: 32-99_공유_상태와_동기화_복습
package conc.sharing

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

// region quiz-cache
suspend fun loadsInCache(dispatcher: CoroutineDispatcher): Int {
    val cache = mutableMapOf<String, Int>()
    var loads = 0
    withContext(dispatcher.limitedParallelism(1)) {
        repeat(3) {
            launch {
                if ("커피" !in cache) {
                    loads++
                    cache["커피"] = priceOf(4000)
                }
            }
        }
    }
    return loads
}
// endregion

// region quiz-transfer
class Purse(var coins: Int) {
    val mutex = Mutex()
}

suspend fun move(from: Purse, to: Purse, coins: Int) = from.mutex.withLock {
    askShop()
    to.mutex.withLock {
        from.coins -= coins
        to.coins += coins
    }
}

suspend fun moveBothWays(): String {
    val mine = Purse(10)
    val yours = Purse(10)
    val done = withTimeoutOrNull(1000.milliseconds) {
        launch { move(mine, yours, 3) }
        launch { move(yours, mine, 5) }
    }
    return if (done == null) "끝나지 않아요" else "${mine.coins}, ${yours.coins}"
}
// endregion

// region desk
class SeatDesk(seats: Set<String>, private val pay: suspend (String) -> Boolean) {
    private val mutex = Mutex()
    private val free = seats.toMutableSet()
    private val owners = mutableMapOf<String, String>()
    private val terminals = Semaphore(2)

    suspend fun book(seat: String, name: String): Boolean {
        if (!mutex.withLock { free.remove(seat) }) return false
        var isPaid = false
        try {
            isPaid = terminals.withPermit { pay(name) }
        } finally {
            withContext(NonCancellable) { settle(seat, name, isPaid) }
        }
        return isPaid
    }

    suspend fun owners(): Map<String, String> = mutex.withLock { owners.toMap() }

    private suspend fun settle(seat: String, name: String, isPaid: Boolean) = mutex.withLock {
        if (isPaid) owners[seat] = name else free += seat
    }
}
// endregion

// region evening
suspend fun evening(log: MutableList<String>): Map<String, String> = coroutineScope {
    val desk = SeatDesk(setOf("A1", "A2", "A3")) { name ->
        log += "$name 결제 시작"
        delay(100.milliseconds)
        name != "지우"
    }
    suspend fun visit(name: String, seat: String) {
        log += "$name $seat: ${if (desk.book(seat, name)) "예매" else "실패"}"
    }
    val first = launch { visit("민지", "A1") }
    launch { visit("준호", "A1") }
    launch { visit("서연", "A2") }
    launch { visit("지우", "A3") }
    delay(50.milliseconds)
    first.cancel()
    delay(10.milliseconds)
    visit("준호", "A1")
    visit("하준", "A3")
    desk.owners()
}
// endregion
