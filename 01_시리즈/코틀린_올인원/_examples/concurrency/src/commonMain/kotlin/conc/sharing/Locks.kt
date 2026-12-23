// 노트: 32-03_Mutex와_Semaphore
package conc.sharing

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

// region restroom
suspend fun shareKey(log: MutableList<String>) = coroutineScope {
    val key = Mutex()
    for (name in listOf("민지", "준호", "서연")) launch {
        key.withLock {
            log += "$name 들어감"
            delay(100.milliseconds)
            log += "$name 나옴"
        }
    }
}
// endregion

// region reentrant
class Notebook {
    private val mutex = Mutex()
    private val lines = mutableListOf<String>()

    suspend fun add(line: String) = mutex.withLock { lines += line }

    suspend fun addAll(new: List<String>) = mutex.withLock {
        for (line in new) add(line)
    }
}

suspend fun stuck(): Boolean = withTimeoutOrNull(1000.milliseconds) { Notebook().addAll(listOf("가")) } == null
// endregion

// region split
class SafeNotebook {
    private val mutex = Mutex()
    private val lines = mutableListOf<String>()

    suspend fun add(line: String) = mutex.withLock { addLocked(line) }

    suspend fun addAll(new: List<String>) = mutex.withLock { new.forEach(::addLocked) }

    suspend fun all(): List<String> = mutex.withLock { lines.toList() }

    private fun addLocked(line: String) {
        lines += line
    }
}
// endregion

// region owner
suspend fun lockTwiceWithOwner(): String {
    val mutex = Mutex()
    val me = "민지"
    mutex.lock(me)
    return try {
        mutex.lock(me)
        "또 잠갔어요"
    } catch (e: IllegalStateException) {
        "이미 쥐고 있어요"
    }
}
// endregion

// region cancel
suspend fun cancelHolderAndWaiter(log: MutableList<String>) = coroutineScope {
    val key = Mutex()
    suspend fun use(name: String) = key.withLock {
        log += "$name 들어감"
        delay(300.milliseconds)
        log += "$name 나옴"
    }
    val holder = launch { use("민지") }
    val waiter = launch { use("준호") }
    launch { use("서연") }
    delay(50.milliseconds)
    waiter.cancel()
    delay(50.milliseconds)
    holder.cancel()
}
// endregion

// region downloads
suspend fun download(file: Int, log: MutableList<String>) {
    log += "$file 시작"
    delay(100.milliseconds)
    log += "$file 끝"
}

suspend fun downloadWithPermits(log: MutableList<String>) = coroutineScope {
    val permits = Semaphore(2)
    for (file in 1..4) launch { permits.withPermit { download(file, log) } }
}
// endregion

// region parallelism
suspend fun downloadOnTwoThreads(dispatcher: CoroutineDispatcher, log: MutableList<String>) =
    withContext(dispatcher.limitedParallelism(2)) {
        for (file in 1..4) launch { download(file, log) }
    }
// endregion
