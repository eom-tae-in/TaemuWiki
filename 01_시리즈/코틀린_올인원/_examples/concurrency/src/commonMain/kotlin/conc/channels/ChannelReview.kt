// 채널과 select 복습 — 퀴즈와 인쇄실 (노트 31-99)
package conc.channels

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ClosedSendChannelException
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlin.time.Duration.Companion.milliseconds

// region quiz-fits
fun quizFits(box: Channel<Int>): Pair<Int, List<Int>> {
    val success = (1..5).count { box.trySend(it).isSuccess }
    val left = generateSequence { box.tryReceive().getOrNull() }.toList()
    return success to left
}
// endregion

// region quiz-close
suspend fun quizClose(log: MutableList<String>) {
    val box = Channel<String>(capacity = 3)
    box.send("가")
    box.send("나")
    box.close()
    log += "넣기 ${box.trySend("다").isSuccess}"
    box.consumeEach { log += it }
    log += "꺼내기 ${box.tryReceive().isClosed}"
}
// endregion

// region quiz-who-closes
suspend fun quizWhoCloses(log: MutableList<String>) = coroutineScope {
    val box = Channel<String>(capacity = 10)
    launch { box.send("빠른 사람"); box.close() }
    launch {
        delay(100.milliseconds)
        try { box.send("느린 사람") } catch (e: ClosedSendChannelException) { log += "느린 사람: 닫혀 있어요" }
    }
    for (item in box) log += item
}
// endregion

// region print-job
private class PrintJob(val title: String, val pages: Int, parent: Job) {
    val printed = CompletableDeferred<String>(parent)
}
// endregion

// region print-room
class PrintRoom(private val scope: CoroutineScope, private val printPage: suspend (String) -> Unit) {
    private val urgent = Channel<PrintJob>(capacity = 2)
    private val normal = Channel<PrintJob>(capacity = 2)

    init {
        scope.launch { while (true) print(nextJob() ?: break) }
    }

    suspend fun request(title: String, pages: Int, isUrgent: Boolean = false): String {
        val job = PrintJob(title, pages, scope.coroutineContext.job)
        (if (isUrgent) urgent else normal).send(job)
        return job.printed.await()
    }

    fun close() {
        urgent.close()
        normal.close()
    }

    private suspend fun nextJob(): PrintJob? = select {
        urgent.onReceiveCatching { it.getOrNull() ?: normal.receiveCatching().getOrNull() }
        normal.onReceive { it }
    }

    private suspend fun print(job: PrintJob) {
        repeat(job.pages) { printPage(job.title) }
        job.printed.complete("${job.title} ${job.pages}쪽")
    }
}
// endregion
