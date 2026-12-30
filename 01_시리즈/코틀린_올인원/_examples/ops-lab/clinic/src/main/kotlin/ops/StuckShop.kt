package ops

import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

// region stuck
private val kitchen = Dispatchers.Default.limitedParallelism(2, "주방")

suspend fun makeOrder(menu: String): String = withContext(kitchen) {
    runBlocking(kitchen) { grind(menu) }   // 자리를 쥔 채 기다린다
}

suspend fun grind(menu: String): String {
    delay(10.milliseconds)
    return "$menu 완성"
}
// endregion

fun main() = runBlocking<Unit> {
    println("pid ${ProcessHandle.current().pid()}")
    for (menu in listOf("라테", "모카", "차")) {
        launch(CoroutineName(menu)) { println(makeOrder(menu)) }
    }
}
