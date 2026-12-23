// 코루틴 빌더 (노트 25-02_코루틴_빌더)
package conc.coroutines

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// region launch-order
suspend fun launchOrder(): List<String> = coroutineScope {
    val log = mutableListOf<String>()
    val job = launch {
        log += "코루틴 시작"
        delay(100)
        log += "코루틴 끝"
    }
    log += "launch 다음 줄"
    job.join()
    log += "join 다음 줄"
    log
}
// endregion

// region async-result
suspend fun total(): Int = coroutineScope {
    val seoul = async { temperature("서울") }
    val jeju = async { temperature("제주도") }
    seoul.await() + jeju.await()
}
// endregion

// region undispatched
suspend fun startOrders(): List<String> = coroutineScope {
    val log = mutableListOf<String>()
    launch { log += "보통" }
    launch(start = CoroutineStart.UNDISPATCHED) {
        log += "바로 시작"
        delay(10)
        log += "바로 시작한 쪽의 나머지"
    }
    val lazy = launch(start = CoroutineStart.LAZY) { log += "미룬 것" }
    log += "본문"
    delay(50)
    lazy.start()
    lazy.join()
    log
}
// endregion

// region scope-waits
suspend fun scopeWaits(): List<String> {
    val log = mutableListOf<String>()
    coroutineScope {
        launch {
            delay(100)
            log += "자식 끝"
        }
        log += "블록의 마지막 줄"
    }
    log += "coroutineScope 다음 줄"
    return log
}
// endregion
