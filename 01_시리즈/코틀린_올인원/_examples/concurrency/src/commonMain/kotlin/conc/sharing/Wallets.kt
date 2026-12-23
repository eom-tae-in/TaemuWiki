// 노트: 32-01_코루틴의_경쟁_조건, 32-03_Mutex와_Semaphore, 32-04_스레드_가두기와_액터_패턴
package conc.sharing

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

// region wallet
interface Wallet {
    val points: Int
    suspend fun spend(price: Int): Boolean
}

class CarelessWallet(override var points: Int) : Wallet {
    override suspend fun spend(price: Int): Boolean {
        if (points < price) return false
        askShop()
        points -= price
        return true
    }
}

/** 가게에 물어보고 답을 기다린다 */
suspend fun askShop() = delay(100.milliseconds)
// endregion

// region buy-twice
suspend fun buyTwice(wallet: Wallet, log: MutableList<String>) = coroutineScope {
    for (item in listOf("커피", "케이크")) launch {
        log += "$item: ${if (wallet.spend(700)) "샀어요" else "포인트가 모자라요"}"
    }
}
// endregion

// region total-lost
suspend fun totalLost(prices: List<Int>): Int = coroutineScope {
    var total = 0
    prices.map { price -> launch { total += priceOf(price) } }.forEach { it.join() }
    total
}

suspend fun priceOf(price: Int): Int {
    askShop()
    return price
}
// endregion

// region total-kept
suspend fun totalKept(prices: List<Int>): Int = coroutineScope {
    var total = 0
    prices.map { price ->
        launch {
            val answer = priceOf(price)
            total += answer
        }
    }.forEach { it.join() }
    total
}
// endregion

// region total-returned
suspend fun totalReturned(prices: List<Int>): Int = coroutineScope {
    prices.map { price -> async { priceOf(price) } }.awaitAll().sum()
}
// endregion

// region locked-wallet
class LockedWallet(points: Int) : Wallet {
    private val mutex = Mutex()
    override var points = points
        private set

    override suspend fun spend(price: Int): Boolean = mutex.withLock {
        if (points < price) return false
        askShop()
        points -= price
        true
    }
}
// endregion

// region confined-wallet
class ConfinedWallet(points: Int, dispatcher: CoroutineDispatcher) : Wallet {
    private val oneAtATime = dispatcher.limitedParallelism(1)
    override var points = points
        private set

    override suspend fun spend(price: Int): Boolean = withContext(oneAtATime) {
        if (points < price) return@withContext false
        askShop()
        points -= price
        true
    }
}
// endregion
