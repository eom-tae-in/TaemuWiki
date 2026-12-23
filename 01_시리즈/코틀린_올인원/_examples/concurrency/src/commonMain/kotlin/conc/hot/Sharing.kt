// stateIn과 shareIn — 콜드 흐름 하나를 여럿이 나눠 듣게 만든다
package conc.hot

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

// region thermometer
fun thermometer(log: MutableList<String>): Flow<Int> = flow {
    log += "온도계 연결"
    try {
        var degree = 20
        while (true) {
            emit(degree++)
            delay(100.milliseconds)
        }
    } finally {
        log += "온도계 끊음"
    }
}
// endregion

// region cold-twice
suspend fun twoScreensCold(log: MutableList<String>) = coroutineScope {
    val degrees = thermometer(log)
    val screens = List(2) { launch { degrees.collect { } } }
    delay(50.milliseconds)
    screens.forEach { it.cancel() }
}
// endregion

// region state-in
class RoomModel(scope: CoroutineScope, log: MutableList<String>) {
    val degree: StateFlow<Int?> =
        thermometer(log).stateIn(scope, SharingStarted.WhileSubscribed(5.seconds), initialValue = null)
}
// endregion

// region two-screens
suspend fun twoScreensShared(log: MutableList<String>) = coroutineScope {
    val modelScope = CoroutineScope(coroutineContext + Job())
    val model = RoomModel(modelScope, log)
    log += "처음 값 ${model.degree.value}"
    val screens = List(2) { launch { model.degree.collect { } } }
    delay(150.milliseconds)
    log += "지금 값 ${model.degree.value}"
    screens.forEach { it.cancel() }
    delay(1.seconds)
    log += "1초 뒤에도 연결됨"
    delay(5.seconds)
    log += "남은 값 ${model.degree.value}"
    modelScope.cancel()
}
// endregion

// region strategies
suspend fun strategy(started: SharingStarted, log: MutableList<String>) = coroutineScope {
    val sharing = CoroutineScope(coroutineContext + Job())
    val degrees = thermometer(log).stateIn(sharing, started, initialValue = 0)
    delay(100.milliseconds)
    log += "화면 켬"
    val screen = launch { degrees.collect { } }
    delay(100.milliseconds)
    screen.cancel()
    log += "화면 끔"
    delay(100.milliseconds)
    log += "범위 끝"
    sharing.coroutineContext.job.cancelAndJoin()
}
// endregion

// region wrong
class WrongModel(private val scope: CoroutineScope, private val log: MutableList<String>) {
    fun degree(): SharedFlow<Int> = thermometer(log).shareIn(scope, SharingStarted.Eagerly, replay = 1)
}
// endregion

suspend fun callTwice(log: MutableList<String>) = coroutineScope {
    val sharing = CoroutineScope(coroutineContext + Job())
    val model = WrongModel(sharing, log)
    model.degree().first()
    model.degree().first()
    log += "두 번 물어봄"
    sharing.coroutineContext.job.cancelAndJoin()
}

// region first-value
suspend fun firstDegree(scope: CoroutineScope, log: MutableList<String>): StateFlow<Int> =
    thermometer(log).stateIn(scope)
// endregion
