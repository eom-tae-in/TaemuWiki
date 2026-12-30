// 같은 일을 채널과 Flow로 — 한 명이 하나씩, 아니면 모두에게 (노트 31-05)
package conc.channels

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

// region who-gets-it
suspend fun byChannel(log: MutableList<String>) = coroutineScope {
    val orders = Channel<Int>()
    val cooks = listOf("민지", "준호").map { name -> launch { for (order in orders) log += "$name $order" } }
    delay(10.milliseconds)
    for (order in 1..3) { orders.send(order); delay(10.milliseconds) }
    cooks.forEach { it.cancel() }
}

suspend fun bySharedFlow(log: MutableList<String>) = coroutineScope {
    val orders = MutableSharedFlow<Int>()
    val cooks = listOf("민지", "준호").map { name -> launch { orders.collect { log += "$name $it" } } }
    delay(10.milliseconds)
    for (order in 1..3) { orders.emit(order); delay(10.milliseconds) }
    cooks.forEach { it.cancel() }
}
// endregion

// region shrink-channel
suspend fun shrinkByChannel(photos: List<String>): List<String> = coroutineScope {
    val waiting = Channel<String>()
    val workers = List(3) { async { buildList { for (photo in waiting) add(shrink(photo)) } } }
    for (photo in photos) waiting.send(photo)
    waiting.close()
    workers.flatMap { it.await() }
}
// endregion

// region shrink-flow
@OptIn(ExperimentalCoroutinesApi::class)
suspend fun shrinkByFlow(photos: List<String>): List<String> =
    photos.asFlow()
        .flatMapMerge(concurrency = 3) { photo -> flow { emit(shrink(photo)) } }
        .toList()
// endregion

// region shrink
suspend fun shrink(photo: String): String {
    delay(100.milliseconds)
    return "작은 $photo"
}
// endregion

// region hide-channel
class DoorBell {
    private val _rings = Channel<String>(Channel.BUFFERED)
    val rings: Flow<String> = _rings.receiveAsFlow()

    fun ring(who: String): Boolean = _rings.trySend(who).isSuccess
}
// endregion

// region collect-twice
suspend fun collectTwice(log: MutableList<String>) {
    val letters = Channel<String>(capacity = 2)
    letters.send("편지")
    letters.close()
    val once = letters.consumeAsFlow()
    log += "첫 번째 ${once.toList()}"
    try { once.toList() } catch (e: IllegalStateException) { log += "두 번째는 안 돼요" }
}
// endregion
