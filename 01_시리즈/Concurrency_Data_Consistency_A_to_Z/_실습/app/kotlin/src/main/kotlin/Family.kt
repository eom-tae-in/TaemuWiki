import java.util.Collections
import kotlin.system.measureTimeMillis
import kotlinx.coroutines.*

/** 함께 시작한 일은 함께 끝나요. 하나가 실패하면 나머지에도 취소가 전해져요. */
val finished: MutableSet<String> = Collections.synchronizedSet(sortedSetOf())

suspend fun call(name: String, ms: Long, fail: Boolean = false): String {
    delay(ms)
    if (fail) error("$name 실패")
    finished += name
    return name
}

fun main() = runBlocking(Dispatchers.Default) {
    // #region family
    suspend fun screen() = coroutineScope {
        val user = async { call("회원", 100) }
        val bike = async { call("자전거", 50, fail = true) }
        val fee = async { call("요금", 400) }
        "${user.await()} ${bike.await()} ${fee.await()}"
    }
    // #endregion
    val ms = measureTimeMillis { println("coroutineScope: " + runCatching { screen() }.exceptionOrNull()?.message) }
    println("약 ${Math.round(ms / 50.0) * 50}ms 뒤에 앎, 0.5초 더 기다린 뒤 끝까지 한 일: ${delay(500).let { finished.toList() }}")

    finished.clear()
    // #region alone
    val shown = supervisorScope {
        val user = async { call("회원", 100) }
        val ad = async { call("광고", 50, fail = true) }
        user.await() + ", 광고는 " + runCatching { ad.await() }.getOrDefault("비워 둠")
    }
    // #endregion
    println("supervisorScope: $shown")
}
