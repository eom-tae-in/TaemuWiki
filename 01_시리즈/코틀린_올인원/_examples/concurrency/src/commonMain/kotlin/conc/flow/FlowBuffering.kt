// 노트: 29-05_Flow_버퍼링과_배압
package conc.flow

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.onEach
import kotlin.time.Duration.Companion.milliseconds

// region camera
fun photos(log: MutableList<String>): Flow<Int> = flow {
    for (number in 1..3) {
        delay(100.milliseconds)
        log += "카메라: $number 찍음"
        emit(number)
    }
}

suspend fun save(number: Int, log: MutableList<String>) {
    log += "저장: $number 시작"
    delay(250.milliseconds)
    log += "저장: $number 끝"
}
// endregion

// region four-ways
suspend fun plain(log: MutableList<String>) = photos(log).collect { save(it, log) }

suspend fun buffered(log: MutableList<String>) = photos(log).buffer().collect { save(it, log) }

suspend fun conflated(log: MutableList<String>) = photos(log).conflate().collect { save(it, log) }

suspend fun latestOnly(log: MutableList<String>) = photos(log).collectLatest { save(it, log) }
// endregion

// region overflow
fun ticks(): Flow<Int> = flow { for (tick in 1..6) { emit(tick); delay(10.milliseconds) } }

suspend fun slowly(flow: Flow<Int>): List<Int> = flow.onEach { delay(100.milliseconds) }.toList()

suspend fun overflowing(): Map<String, List<Int>> = mapOf(
    "기다림" to slowly(ticks().buffer(2)),
    "옛것 버림" to slowly(ticks().buffer(2, BufferOverflow.DROP_OLDEST)),
    "새것 버림" to slowly(ticks().buffer(2, BufferOverflow.DROP_LATEST)),
)
// endregion
