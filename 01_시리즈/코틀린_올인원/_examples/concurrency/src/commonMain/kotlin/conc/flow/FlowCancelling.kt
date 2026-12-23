// 노트: 29-07_Flow_취소
package conc.flow

import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.cancellable
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

// region clock
fun clock(log: MutableList<String>): Flow<Int> = flow {
    log += "시계: 켬"
    try {
        var second = 0
        while (true) {
            emit(++second)
            delay(100.milliseconds)
        }
    } finally {
        log += "시계: 끔"
    }
}
// endregion

// region leave-screen
suspend fun leaveScreen(log: MutableList<String>) = coroutineScope {
    val screen = launch { clock(log).collect { log += "화면: ${it}초" } }
    delay(250.milliseconds)
    log += "바깥: 화면을 닫음"
    screen.cancelAndJoin()
    log += "바깥: 다 정리됨"
}
// endregion

// region take-two
private fun reason(cause: Throwable?) = if (cause == null) "정상" else "중단됨"

suspend fun takeTwo(log: MutableList<String>) {
    clock(log)
        .onCompletion { cause -> log += "완료 위: ${reason(cause)}" }
        .take(2)
        .onCompletion { cause -> log += "완료 아래: ${reason(cause)}" }
        .collect { log += "화면: ${it}초" }
    log += "화면: 다음 줄"
}
// endregion

// region for-a-while
suspend fun forAWhile(log: MutableList<String>) {
    withTimeoutOrNull(150.milliseconds) { clock(log).collect { log += "화면: ${it}초" } }
    log += "화면: 다음 줄"
}
// endregion

// region busy
suspend fun stopAtTwo(numbers: Flow<Int>, log: MutableList<String>) = coroutineScope {
    launch {
        numbers.collect { number ->
            log += "$number"
            if (number == 2) currentCoroutineContext().cancel()
        }
    }
}

val fromList: Flow<Int> = (1..4).asFlow()
val fromBuilder: Flow<Int> = flow { for (number in 1..4) emit(number) }
val checked: Flow<Int> = fromList.cancellable()
// endregion
