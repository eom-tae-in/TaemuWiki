@file:OptIn(ExperimentalForeignApi::class, ObsoleteWorkersApi::class, ExperimentalAtomicApi::class)

import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.native.concurrent.ObsoleteWorkersApi
import kotlin.native.concurrent.TransferMode
import kotlin.native.concurrent.Worker
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import platform.CoreFoundation.CFRunLoopRunInMode
import platform.CoreFoundation.kCFRunLoopDefaultMode
import platform.posix.pthread_threadid_np
import platform.posix.sleep
import platform.posix.uint64_tVar

fun threadId(): ULong = memScoped {
    val id = alloc<uint64_tVar>()
    pthread_threadid_np(null, id.ptr)
    id.value
}

// region where
fun where() = runBlocking {
    val main = threadId()
    val threads = List(8) { async(Dispatchers.Default) { sleep(1u); threadId() } }.awaitAll().toSet()
    println("Default: 스레드 ${threads.size}개, 메인 포함? ${main in threads}")
    println("IO: 메인인가? ${withContext(Dispatchers.IO) { threadId() } == main}")
}
// endregion

// region main-queue
fun mainQueue() = runBlocking {
    val job = CoroutineScope(Dispatchers.Main).launch { println("메인에서 했어요") }
    delay(1.seconds)
    println("1초 기다린 뒤 끝났나요? ${job.isCompleted}")
    CFRunLoopRunInMode(kCFRunLoopDefaultMode, 0.1, false)
    println("메인 줄을 돌린 뒤 끝났나요? ${job.isCompleted}")
}
// endregion

// region worker
fun worker() {
    val kitchen = Worker.start(name = "주방")
    val latte = kitchen.execute(TransferMode.SAFE, { "라떼" }) { "$it 나왔어요" }
    println(latte.result)
    kitchen.requestTermination().result
}
// endregion

fun count() = runBlocking {
    val tickets = Tickets()
    val time = measureTime { sell(tickets) }
    println("그냥 더하기 ${tickets.plain}, 원자적 ${tickets.safe.load()} ($time)")
}

// region uncaught
fun uncaught() {
    val kitchen = Worker.start(name = "주방")
    kitchen.executeAfter(0L) { error("우유가 없어요") }
    sleep(1u)
    println("가게는 계속 열려 있어요")
}
// endregion

fun main(args: Array<String>) = when (args.firstOrNull()) {
    "where" -> where()
    "main" -> mainQueue()
    "worker" -> worker()
    "uncaught" -> uncaught()
    else -> count()
}
