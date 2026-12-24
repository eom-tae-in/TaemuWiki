package ops

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

// region kitchen
class Kitchen(burners: Int, private val cooking: Duration = 50.milliseconds) {
    private val burners = Semaphore(burners)

    suspend fun cook() = burners.withPermit { delay(cooking) }
}

suspend fun Kitchen.serve(
    guests: Int,
    clock: TimeSource,
): List<Duration> = coroutineScope {
    val opened = clock.markNow()
    List(guests) {
        async { cook(); opened.elapsedNow() }
    }.awaitAll()
}
// endregion
