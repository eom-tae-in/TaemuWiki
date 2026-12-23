// select — 여러 일을 함께 기다리다 먼저 된 하나를 고르기 (노트 31-04, V38의 장면)
package conc.channels

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.onClosed
import kotlinx.coroutines.channels.onSuccess
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.onTimeout
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.selects.selectUnbiased
import kotlin.time.Duration.Companion.milliseconds

// region desk
suspend fun desk(phone: ReceiveChannel<String>, visit: ReceiveChannel<String>, log: MutableList<String>) {
    repeat(5) {
        val guest = select {
            phone.onReceive { "전화 $it" }
            visit.onReceive { "방문 $it" }
        }
        log += "응대: $guest"
        delay(200.milliseconds)
    }
}
// endregion

// region busy-day
suspend fun busyDay(log: MutableList<String>) = coroutineScope {
    val phone = Channel<String>(Channel.UNLIMITED)
    val visit = Channel<String>(Channel.UNLIMITED)
    launch { desk(phone, visit, log) }
    val arrivals = listOf(100 to "전화 민지", 200 to "방문 준호", 250 to "전화 서연", 350 to "방문 지우", 450 to "전화 하준")
    var now = 0
    for ((time, who) in arrivals) {
        delay((time - now).milliseconds)
        now = time
        log += "옴: $who"
        val (line, name) = who.split(" ")
        if (line == "전화") phone.send(name) else visit.send(name)
    }
}
// endregion

// region first-answer
@OptIn(ExperimentalCoroutinesApi::class)
suspend fun firstAnswer(seoul: Int, busan: Int, log: MutableList<String>) = coroutineScope {
    val servers = listOf(async { ask("서울", seoul, log) }, async { ask("부산", busan, log) })
    val answer = select {
        for (server in servers) server.onAwait { it }
        onTimeout(300.milliseconds) { "답 없음" }
    }
    log += "고름: $answer"
    servers.forEach { it.cancel() }
}
// endregion

// region ask
private suspend fun ask(server: String, takes: Int, log: MutableList<String>): String {
    log += "물어봄: $server"
    delay(takes.milliseconds)
    log += "답함: $server"
    return "$server 서버의 답"
}
// endregion

// region closed-one
suspend fun closedOne(log: MutableList<String>) {
    val phone = Channel<String>()
    val visit = Channel<String>(capacity = 1)
    phone.close()
    visit.send("준호")
    repeat(3) {
        val picked = select {
            phone.onReceiveCatching { result -> result.getOrNull() ?: "전화선이 닫힘" }
            visit.onReceive { "방문 $it" }
        }
        log += picked
    }
}
// endregion

// region until-both-close
suspend fun untilBothClose(phone: ReceiveChannel<String>, visit: ReceiveChannel<String>, log: MutableList<String>) {
    val open = mutableListOf(phone, visit)
    while (open.isNotEmpty()) {
        select<Unit> {
            for (line in open.toList()) {
                line.onReceiveCatching { result ->
                    result.onSuccess { log += it }.onClosed { open -= line }
                }
            }
        }
    }
}
// endregion

// region unbiased
suspend fun countFirstLine(times: Int, unbiased: Boolean): Int {
    val phone = Channel<Int>(Channel.UNLIMITED)
    val visit = Channel<Int>(Channel.UNLIMITED)
    repeat(times) { phone.send(it); visit.send(it) }
    return (1..times).count {
        if (unbiased) selectUnbiased { phone.onReceive { true }; visit.onReceive { false } }
        else select { phone.onReceive { true }; visit.onReceive { false } }
    }
}
// endregion

// region send-to-free
suspend fun sendToFree(log: MutableList<String>) = coroutineScope {
    val kitchen = Channel<Int>()
    val nextDoor = Channel<Int>()
    launch { for (order in kitchen) { log += "우리 주방 $order"; delay(250.milliseconds) } }
    launch { for (order in nextDoor) log += "옆 가게 $order" }
    for (order in 1..5) {
        delay(100.milliseconds)
        select {
            kitchen.onSend(order) { }
            nextDoor.onSend(order) { }
        }
    }
    kitchen.close()
    nextDoor.close()
}
// endregion
