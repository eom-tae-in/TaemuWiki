// SharedFlow — 모인 사람 모두에게 알리는 방송. replay와 버퍼로 늦은 사람과 느린 사람을 다룬다
package conc.hot

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

// region bell
class SchoolBell {
    private val _rings = MutableSharedFlow<String>()
    val rings: SharedFlow<String> = _rings.asSharedFlow()

    suspend fun ring(what: String) = _rings.emit(what)
}
// endregion

// region bell-use
suspend fun ringThree(log: MutableList<String>) = coroutineScope {
    val bell = SchoolBell()
    bell.ring("아무도 없을 때")
    val classes = listOf("1반", "2반").map { room -> launch { bell.rings.collect { log += "$room $it" } } }
    delay(10.milliseconds)
    bell.ring("수업 시작")
    bell.ring("점심")
    delay(10.milliseconds)
    classes.forEach { it.cancel() }
}
// endregion

// region slow-one
suspend fun slowListener(extra: Int, overflow: BufferOverflow, log: MutableList<String>) = coroutineScope {
    val news = MutableSharedFlow<Int>(extraBufferCapacity = extra, onBufferOverflow = overflow)
    val fast = launch { news.collect { log += "빠름 $it" } }
    val slow = launch { news.collect { delay(100.milliseconds); log += "느림 $it" } }
    delay(10.milliseconds)
    for (number in 1..4) news.emit(number)
    log += "다 보냄"
    delay(500.milliseconds)
    fast.cancel()
    slow.cancel()
}
// endregion

// region try-emit
suspend fun tryEmits(): List<Boolean> = coroutineScope {
    val plain = MutableSharedFlow<Int>()
    val buffered = MutableSharedFlow<Int>(extraBufferCapacity = 1)
    val nobody = plain.tryEmit(1)
    val listeners = listOf(plain, buffered).map { flow -> launch { flow.collect { delay(100.milliseconds) } } }
    delay(10.milliseconds)
    val results = listOf(nobody, plain.tryEmit(2), buffered.tryEmit(2), buffered.tryEmit(3))
    listeners.forEach { it.cancel() }
    results
}
// endregion

// region count
suspend fun whenSomeoneComes(log: MutableList<String>) = coroutineScope {
    val news = MutableSharedFlow<String>()
    val sender = launch {
        news.subscriptionCount.first { it > 0 }
        news.emit("첫 소식")
    }
    log += "듣는 사람 ${news.subscriptionCount.value}명"
    delay(100.milliseconds)
    log += "받음 ${news.first()}"
    sender.join()
}
// endregion

// region on-subscription
suspend fun askAfterReady(log: MutableList<String>) {
    val answers = MutableSharedFlow<String>()
    val answer = answers
        .onSubscription { log += "물어봄"; emit("(기다리는 중)") }
        .first()
    log += answer
}
// endregion
