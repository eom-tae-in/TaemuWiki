// 노트: 32-04_스레드_가두기와_액터_패턴
package conc.sharing

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// region confined-counter
suspend fun countConfined(on: CoroutineDispatcher): Int {
    val oneAtATime = on.limitedParallelism(1)
    var visitors = 0
    crowd(on) { withContext(oneAtATime) { visitors++ } }
    return visitors
}
// endregion

// region confined-coarse
suspend fun countConfinedAtOnce(on: CoroutineDispatcher): Int {
    var visitors = 0
    crowd(on.limitedParallelism(1)) { visitors++ }
    return visitors
}
// endregion

// region own-count
suspend fun countSeparately(on: CoroutineDispatcher): Int {
    val results = Channel<Int>(Channel.UNLIMITED)
    withContext(on) {
        repeat(100) {
            launch {
                var mine = 0
                repeat(1000) { mine++ }
                results.send(mine)
            }
        }
    }
    results.close()
    var visitors = 0
    for (mine in results) visitors += mine
    return visitors
}
// endregion

// region messages
private sealed interface Request {
    class Spend(val price: Int, val answer: CompletableDeferred<Boolean>) : Request
    class Ask(val answer: CompletableDeferred<Int>) : Request
}
// endregion

// region actor
class WalletActor(private val scope: CoroutineScope, points: Int) {
    private val inbox = Channel<Request>()

    init {
        scope.launch {
            var left = points
            for (request in inbox) when (request) {
                is Request.Ask -> request.answer.complete(left)
                is Request.Spend -> {
                    val enough = left >= request.price
                    if (enough) {
                        askShop()
                        left -= request.price
                    }
                    request.answer.complete(enough)
                }
            }
        }
    }
// endregion

    // region actor-functions
    suspend fun spend(price: Int): Boolean = ask { Request.Spend(price, it) }

    suspend fun points(): Int = ask { Request.Ask(it) }

    fun close() = inbox.close()

    private suspend fun <T> ask(request: (CompletableDeferred<T>) -> Request): T {
        val answer = CompletableDeferred<T>(scope.coroutineContext.job)
        try {
            inbox.send(request(answer))
            return answer.await()
        } finally {
            answer.cancel()
        }
    }
    // endregion
}
