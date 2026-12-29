package ch36

import kotlinx.coroutines.*
import lab.Lab.*
import kotlin.system.measureTimeMillis

/** 300ms 뒤에 포기해요. 2초짜리 일이 정말 멈추는지 네 가지로 봐요. */
// #region works
suspend fun waiting() = delay(2000)                          // 스스로 멈출 수 있는 기다림

suspend fun counting(polite: Boolean) = withContext(Dispatchers.Default) {
    val end = System.nanoTime() + 2_000_000_000
    while (System.nanoTime() < end) {
        if (polite) ensureActive()                           // "그만해도 되나요?"
    }
}
suspend fun asking(limitMs: Int) = withContext(Dispatchers.IO) {
    open().use { c ->
        script(c, "SET application_name = 'lab36'")
        script(c, "SET statement_timeout = $limitMs")                // DB에도 알려요
        one<Any>(c, "SELECT pg_sleep(2)")                    // 답이 올 때까지 스레드가 막혀요
    }
}
// #endregion

fun main() {
    fun run(name: String, work: suspend () -> Unit) = runBlocking {
        var said = "끝까지 함"
        val ms = measureTimeMillis {
            try { withTimeout(300) { work() } } catch (e: TimeoutCancellationException) { said = "포기함" } catch (e: java.sql.SQLException) { said = "DB가 멈춤" }
        }
        say("%s%s%,5dms", pad(name, 34), pad(said, 14), ms / 10 * 10)
    }
    say("300ms 뒤에 포기하면              결과          돌아온 때")
    run("delay") { waiting() }
    run("계산, 확인 안 함") { counting(false) }
    run("계산, 사이사이 확인") { counting(true) }
    run("DB 조회, 그대로") { asking(0) }
    run("DB 조회, 남은 시간을 DB에도") { asking(300) }

    // 앱이 스레드째 포기하고 떠나도 DB는 계속 일해요
    val t = Thread { runCatching { runBlocking { asking(0) } } }.apply { isDaemon = true; start() }
    Thread.sleep(300); t.interrupt(); Thread.sleep(200)
    open().use { c -> say("%n앱이 떠난 뒤 DB에서 도는 조회: %s개", one<Any>(c, "SELECT count(*) FROM pg_stat_activity WHERE application_name = 'lab36' AND state = 'active'")) }
    System.exit(0)
}
