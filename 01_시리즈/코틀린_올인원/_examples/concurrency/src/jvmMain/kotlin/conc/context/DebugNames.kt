// 노트: 26-05_CoroutineName과_디버그_모드
package conc.context

import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking

// region names
fun namedWork(): List<String> {
    val log = mutableListOf<String>()
    fun say(message: String) { log += "[${Thread.currentThread().name}] $message" }

    runBlocking(CoroutineName("가게")) {
        say("문 열기")
        val bread = async(CoroutineName("빵 굽기")) { delay(20); say("빵 나옴"); 3 }
        val coffee = async { delay(10); say("커피 나옴"); 4 }
        say("합계 ${bread.await() * coffee.await()}")
    }
    return log
}
// endregion

// region job-text
suspend fun describeMyself(): String = currentCoroutineContext().job.toString().substringBefore('@')
// endregion

fun main() {
    namedWork().forEach(::println)
}
