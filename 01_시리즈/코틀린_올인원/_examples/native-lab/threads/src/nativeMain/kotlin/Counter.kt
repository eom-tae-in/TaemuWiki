@file:OptIn(ExperimentalAtomicApi::class)

import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

// region counter
class Tickets {
    var plain = 0
    val safe = AtomicInt(0)
}

suspend fun sell(tickets: Tickets) = coroutineScope {
    repeat(4) {
        launch(Dispatchers.Default) {
            repeat(100_000) {
                tickets.plain++
                tickets.safe.incrementAndFetch()
            }
        }
    }
}
// endregion
