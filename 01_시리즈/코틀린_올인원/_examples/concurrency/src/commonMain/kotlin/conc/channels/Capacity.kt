// 용량과 넘칠 때의 규칙 (노트 31-02)
package conc.channels

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.toList
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

// region overflow
suspend fun overflowing(rule: BufferOverflow): List<Int> {
    val shelf = Channel<Int>(capacity = 2, onBufferOverflow = rule)
    for (number in 1..5) shelf.send(number)
    shelf.close()
    return shelf.toList()
}
// endregion

// region dropped-silently
suspend fun droppedSilently(log: MutableList<String>) {
    val shelf = Channel<Int>(1, BufferOverflow.DROP_LATEST) { log += "버려짐 $it" }
    shelf.send(1)
    shelf.send(2)
    log += "3 성공? ${shelf.trySend(3).isSuccess}"
    log += "남은 것 ${shelf.receive()}"
}
// endregion

// region default-size
fun fits(shelf: Channel<Int>): Int = (1..1000).count { shelf.trySend(it).isSuccess }
// endregion

// region undelivered
class Tray(val number: Int, private val log: MutableList<String>) {
    fun giveBack() { log += "쟁반 $number 반납" }
}

suspend fun undelivered(log: MutableList<String>) = coroutineScope {
    val shelf = Channel<Tray>(capacity = 2) { tray -> tray.giveBack() }
    val baker = launch(start = CoroutineStart.UNDISPATCHED) {
        for (number in 1..3) shelf.send(Tray(number, log))
    }
    shelf.receive().also { log += "쟁반 ${it.number} 씀" }.giveBack()
    baker.cancelAndJoin()
    shelf.cancel()
}
// endregion

// region sender-cancelled
suspend fun senderCancelled(log: MutableList<String>) = coroutineScope {
    val shelf = Channel<Tray> { tray -> tray.giveBack() }
    val baker = launch { shelf.send(Tray(1, log)) }
    yield()
    baker.cancelAndJoin()
    log += "굽는 사람은 퇴근"
}
// endregion
