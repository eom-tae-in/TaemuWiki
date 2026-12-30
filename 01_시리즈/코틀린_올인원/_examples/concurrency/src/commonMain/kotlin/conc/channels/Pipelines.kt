// produce와 파이프라인, 나눠 받기와 모아 보내기 (노트 31-03)
package conc.channels

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.channels.produce
import kotlinx.coroutines.channels.toList
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

// region stages
@OptIn(ExperimentalCoroutinesApi::class)
fun CoroutineScope.dough(count: Int): ReceiveChannel<String> = produce {
    for (number in 1..count) send("반죽$number")
}

@OptIn(ExperimentalCoroutinesApi::class)
fun CoroutineScope.baked(dough: ReceiveChannel<String>): ReceiveChannel<String> = produce {
    for (piece in dough) {
        delay(100.milliseconds)
        send("$piece→빵")
    }
}
// endregion

// region pipeline
suspend fun pipeline(log: MutableList<String>) = coroutineScope {
    for (bread in baked(dough(3))) {
        log += "$bread 포장"
        delay(100.milliseconds)
    }
    log += "끝"
}
// endregion

// region fan-out
suspend fun fanOut(workers: Int, log: MutableList<String>) = coroutineScope {
    val orders = dough(6)
    repeat(workers) { index ->
        launch {
            for (piece in orders) {
                delay(100.milliseconds)
                log += "${index + 1}번 오븐 $piece"
            }
        }
    }
}
// endregion

// region fan-in
suspend fun fanIn(log: MutableList<String>) = coroutineScope {
    val shelf = Channel<String>()
    launch {
        coroutineScope {
            launch { repeat(3) { delay(100.milliseconds); shelf.send("오븐 빵") } }
            launch { repeat(2) { delay(160.milliseconds); shelf.send("튀김 빵") } }
        }
        shelf.close()
    }
    for (bread in shelf) log += bread
}
// endregion

// region stop-early
suspend fun stopEarly(log: MutableList<String>) = coroutineScope {
    val endless = endlessDough(log)
    log += endless.receive()
    log += endless.receive()
    endless.cancel()
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun CoroutineScope.endlessDough(log: MutableList<String>) = produce {
    try {
        var number = 1
        while (true) send("반죽${number++}")
    } finally {
        log += "반죽하는 사람 퇴근"
    }
}
// endregion

// region consume-each-trap
class Burnt : Exception("태웠어요")

suspend fun burnTheFirst(useConsumeEach: Boolean): List<Int> {
    val orders = Channel<Int>(capacity = 4)
    for (number in 1..4) orders.send(number)
    orders.close()
    try {
        if (useConsumeEach) orders.consumeEach { throw Burnt() } else for (order in orders) throw Burnt()
    } catch (e: Burnt) {
        // 이 사람은 그만두고, 남은 주문은 다른 사람이 맡아요
    }
    return orders.toList()
}
// endregion

// region oven-fails
@OptIn(ExperimentalCoroutinesApi::class)
suspend fun ovenFails(log: MutableList<String>) {
    try {
        coroutineScope {
            val breads = produce { send(1); throw Burnt() }
            for (bread in breads) log += "빵 $bread"
        }
    } catch (e: Burnt) {
        log += "가게까지 전해짐: ${e.message}"
    }
}
// endregion
