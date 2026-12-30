// 노트: 28-06_디스패처_내부_동작
package conc.internals

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import kotlin.coroutines.CoroutineContext

// region queue
class QueueDispatcher(private val log: MutableList<String>) : CoroutineDispatcher() {
    private val tasks = ArrayDeque<Runnable>()

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        log += "줄 세움"
        tasks.addLast(block)
    }

    fun runAll() {
        while (true) (tasks.removeFirstOrNull() ?: return).run()
    }
}
// endregion

// region queue-run
fun twoGuests(): List<String> {
    val log = mutableListOf<String>()
    val dispatcher = QueueDispatcher(log)
    val scope = CoroutineScope(dispatcher)
    scope.launch { log += "가1"; yield(); log += "가2" }
    scope.launch { log += "나1"; yield(); log += "나2" }
    log += "launch 둘 다 돌아옴"
    dispatcher.runAll()
    return log
}
// endregion

// region undispatched
fun undispatched(): List<String> {
    val log = mutableListOf<String>()
    val dispatcher = QueueDispatcher(log)
    CoroutineScope(dispatcher).launch(start = CoroutineStart.UNDISPATCHED) {
        log += "바로 시작"
        yield()
        log += "이어서"
    }
    log += "launch 돌아옴"
    dispatcher.runAll()
    return log
}
// endregion

// region no-dispatch
class ImmediateDispatcher(private val queue: QueueDispatcher, var alreadyHere: Boolean) : CoroutineDispatcher() {
    override fun isDispatchNeeded(context: CoroutineContext) = !alreadyHere

    override fun dispatch(context: CoroutineContext, block: Runnable) = queue.dispatch(context, block)
}

fun immediate(alreadyHere: Boolean): List<String> {
    val log = mutableListOf<String>()
    val queue = QueueDispatcher(log)
    CoroutineScope(ImmediateDispatcher(queue, alreadyHere)).launch { log += "본문" }
    log += "launch 돌아옴"
    queue.runAll()
    return log
}
// endregion

// region unconfined
fun unconfined(): List<String> {
    val log = mutableListOf<String>()
    CoroutineScope(Dispatchers.Unconfined).launch {
        log += "바깥 1"
        launch { log += "안" }
        log += "바깥 2"
    }
    log += "launch 돌아옴"
    return log
}
// endregion
