// 노트: 27-01_협력적_취소
package conc.cancel

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

// region sort-photos
suspend fun sortPhotos(log: MutableList<String>, betweenPhotos: suspend () -> Unit) {
    for (number in 1..4) {
        log += "사진 $number"
        if (number == 2) {
            currentCoroutineContext().cancel()   // 다른 곳에서 취소했다고 해요
            log += "취소됨"
        }
        betweenPhotos()
    }
    log += "다 정리함"
}
// endregion

// region sort-runs
suspend fun ignoring(log: MutableList<String>) = coroutineScope {
    launch { sortPhotos(log) { } }
}

suspend fun checking(log: MutableList<String>) = coroutineScope {
    launch { sortPhotos(log) { currentCoroutineContext().ensureActive() } }
}

suspend fun yielding(log: MutableList<String>) = coroutineScope {
    launch { sortPhotos(log) { yield() } }
}
// endregion

// region take-turns
suspend fun takeTurns(polite: Boolean): String = coroutineScope {
    val turns = StringBuilder()
    for (name in listOf("가", "나")) {
        launch {
            repeat(3) {
                turns.append(name)
                if (polite) yield()
            }
        }
    }
    turns
}.toString()
// endregion

// region save-progress
suspend fun countUntilStopped(progress: MutableList<Int>) {
    var count = 0
    while (currentCoroutineContext().isActive) {
        count++
        if (count == 1_000) currentCoroutineContext().cancel()
    }
    progress += count
}
// endregion

// region before-start
suspend fun cancelBeforeStart(): List<String> = coroutineScope {
    val log = mutableListOf<String>()
    launch {
        try {
            log += "시작"
        } finally {
            log += "정리"
        }
    }.cancel()
    delay(10)
    log
}
// endregion

// region clock
suspend fun showClock(seconds: MutableList<Int>) = coroutineScope {
    val clock = launch {
        var now = 0
        while (true) {
            seconds += now++
            delay(1_000)
        }
    }
    delay(2_500)
    clock.cancel()
}
// endregion

// region hold
suspend fun holdOpen(log: MutableList<String>) {
    log += "등록"
    try {
        awaitCancellation()
    } finally {
        log += "해제"
    }
}
// endregion
