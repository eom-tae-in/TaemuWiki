// 채널 기초 — 건네기, 닫기, 나눠 받기, 기다리지 않기 (노트 31-01)
package conc.channels

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ClosedReceiveChannelException
import kotlinx.coroutines.channels.ClosedSendChannelException
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

// region hand-over
suspend fun handOver(log: MutableList<String>) = coroutineScope {
    val shelf = Channel<String>()
    launch {
        shelf.send("식빵")
        shelf.send("바게트")
        shelf.close()
    }
    for (bread in shelf) log += "포장: $bread"
    log += "오늘 빵은 끝"
}
// endregion

// region two-sides
suspend fun bake(shelf: SendChannel<String>) {
    shelf.send("식빵")
    shelf.close()
}

suspend fun pack(shelf: ReceiveChannel<String>): Int {
    var count = 0
    for (bread in shelf) count++
    return count
}
// endregion

// region one-each
suspend fun twoPackers(log: MutableList<String>) = coroutineScope {
    val shelf = Channel<Int>()
    for (name in listOf("민지", "준호")) {
        launch { for (number in shelf) { log += "$name $number"; delay(100.milliseconds) } }
    }
    for (number in 1..5) shelf.send(number)
    shelf.close()
}
// endregion

// region after-close
suspend fun afterClose(log: MutableList<String>) {
    val shelf = Channel<Int>(capacity = 2)
    shelf.send(1)
    shelf.send(2)
    shelf.close()
    try { shelf.send(3) } catch (e: ClosedSendChannelException) { log += "더는 못 올려요" }
    log += "남은 빵 ${shelf.receive()}, ${shelf.receive()}"
    try { shelf.receive() } catch (e: ClosedReceiveChannelException) { log += "더는 없어요" }
    log += "닫힘? ${shelf.receiveCatching().isClosed}"
}
// endregion

// region cancel-shelf
suspend fun cancelShelf(log: MutableList<String>) {
    val shelf = Channel<Int>(capacity = 2)
    shelf.send(1)
    shelf.send(2)
    shelf.cancel()
    try { for (number in shelf) log += "빵 $number" } catch (e: CancellationException) { log += "선반째 치웠어요" }
}
// endregion

// region close-with-cause
class OvenBroken : Exception("오븐이 고장 났어요")

suspend fun closeWithCause(log: MutableList<String>) {
    val shelf = Channel<Int>(capacity = 2)
    shelf.send(1)
    shelf.close(OvenBroken())
    try { for (number in shelf) log += "빵 $number" } catch (e: OvenBroken) { log += e.message!! }
}
// endregion

// region try
fun withoutWaiting(): List<String> {
    val shelf = Channel<Int>(capacity = 1)
    val results = listOf(shelf.tryReceive(), shelf.trySend(1), shelf.trySend(2), shelf.tryReceive())
    shelf.close()
    return (results + shelf.trySend(3)).map { if (it.isSuccess) "성공" else if (it.isClosed) "닫힘" else "실패" }
}
// endregion

// region forgot-close
suspend fun forgotToClose(log: MutableList<String>) {
    val finished = withTimeoutOrNull(10.seconds) {
        coroutineScope {
            val shelf = Channel<Int>()
            launch { shelf.send(1) }
            for (number in shelf) log += "빵 $number"
        }
    }
    log += if (finished == null) "10초를 기다려도 안 끝남" else "끝남"
}
// endregion
