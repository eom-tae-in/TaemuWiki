// 노트: 27-07_코루틴_취소의_함정, 27-04_코루틴_예외_전파
package conc.cancel

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlin.time.Duration
import kotlin.time.measureTime

// region stop-blocking
suspend fun timeToStop(block: suspend (started: () -> Unit) -> Unit): Duration = coroutineScope {
    val started = CompletableDeferred<Unit>()
    val job = launch(Dispatchers.IO) { block { started.complete(Unit) } }
    started.await()
    measureTime { job.cancelAndJoin() }
}

suspend fun blockedUntilDone(): Duration = timeToStop { started ->
    started()
    Thread.sleep(500)
}

suspend fun interrupted(): Duration = timeToStop { started ->
    runInterruptible {
        started()
        Thread.sleep(500)
    }
}
// endregion

// region first-wins
suspend fun firstFailureWins(): List<String?> = try {
    coroutineScope {
        launch { delay(10); throw Offline("날씨") }
        launch {
            try { delay(1_000) } finally { throw IllegalStateException("정리 실패") }
        }
    }
    emptyList()
} catch (e: Offline) {
    listOf(e.message) + e.suppressed.map { it.message }
}
// endregion
