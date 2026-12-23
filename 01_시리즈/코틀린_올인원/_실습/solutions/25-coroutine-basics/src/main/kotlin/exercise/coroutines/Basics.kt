// 실습 정답: 코루틴 기초 (안내 실습_25_코루틴_기초, 해설 해설_25_코루틴_기초)
package exercise.coroutines

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.coroutines.CoroutineContext

suspend fun <T> logged(log: MutableList<String>, name: String, block: suspend () -> T): T {
    log += "$name 시작"
    val result = try {
        block()
    } catch (e: Throwable) {
        log += "$name 실패"
        throw e
    }
    log += "$name 끝"
    return result
}

suspend fun totalPrice(items: List<String>, priceOf: suspend (String) -> Int): Int = coroutineScope {
    items.map { async { priceOf(it) } }.awaitAll().sum()
}

interface Library {
    suspend fun findMember(name: String): Int

    suspend fun borrowed(memberId: Int): List<String>

    suspend fun lateFee(memberId: Int): Int
}

suspend fun memberCard(library: Library, name: String): String = coroutineScope {
    val memberId = library.findMember(name)
    val books = async { library.borrowed(memberId) }
    val fee = async { library.lateFee(memberId) }
    "$name: ${books.await().joinToString()} / ${fee.await()}원"
}

class NoSeat(message: String) : Exception(message)

suspend fun reserveAll(seats: List<String>, reserve: suspend (String) -> Int): List<Int>? = try {
    coroutineScope {
        seats.map { async { reserve(it) } }.awaitAll()
    }
} catch (_: NoSeat) {
    null
}

class Stopwatch(context: CoroutineContext) : AutoCloseable {
    private val scope = CoroutineScope(context)
    private var ticking: Job? = null

    var seconds: Int = 0
        private set

    fun start() {
        if (ticking?.isActive == true) return
        ticking = scope.launch {
            while (true) {
                delay(1000)
                seconds++
            }
        }
    }

    fun pause() {
        ticking?.cancel()
        ticking = null
    }

    override fun close() = scope.cancel()
}
