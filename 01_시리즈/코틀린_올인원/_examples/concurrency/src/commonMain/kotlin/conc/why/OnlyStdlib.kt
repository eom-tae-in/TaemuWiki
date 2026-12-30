// kotlinx.coroutines 없이 언어와 표준 라이브러리만으로 (노트 24-03_코루틴의_언어_지원과_라이브러리)
package conc.why

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine

// region run-now
fun <T> runNow(block: suspend () -> T): T {
    var outcome: Result<T>? = null
    block.startCoroutine(Continuation(EmptyCoroutineContext) { outcome = it })
    val finished = outcome ?: error("아직 멈춰 있어요. 기다려 줄 사람이 없어요")
    return finished.getOrThrow()
}
// endregion

// region use-run-now
suspend fun greeting(name: String): String = "안녕, $name"

suspend fun neverResumed(): Unit = suspendCoroutine { }

fun languageOnly(): List<String> = listOf(
    runNow { greeting("다온") },
    runCatching { runNow { neverResumed() } }.exceptionOrNull()?.message.orEmpty(),
)
// endregion

// region stdlib-users
fun evens(): Sequence<Int> = sequence {
    var number = 0
    while (true) {
        yield(number)
        number += 2
    }
}

val depth = DeepRecursiveFunction<Int, Int> { n ->
    if (n == 0) 0 else callRecursive(n - 1) + 1
}
// endregion
