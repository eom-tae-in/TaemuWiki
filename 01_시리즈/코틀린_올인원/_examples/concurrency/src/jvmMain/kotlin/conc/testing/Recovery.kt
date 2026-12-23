// 노트: 33-04_코루틴_디버깅
package conc.testing

import kotlinx.coroutines.CopyableThrowable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

// region lost-caller
suspend fun heatOven(): Int = withContext(Dispatchers.Default) {
    delay(10.milliseconds)   // 데우는 중
    error("오븐이 꺼졌어요")
}

suspend fun bakeBread(): String {
    val degrees = heatOven()
    return "${degrees}도에서 구운 빵"
}
// endregion

// region with-field
class SoldOut(val menu: String) : Exception("$menu 품절")

@OptIn(ExperimentalCoroutinesApi::class)
class CopyableSoldOut(val menu: String) : Exception("$menu 품절"), CopyableThrowable<CopyableSoldOut> {
    override fun createCopy() = CopyableSoldOut(menu).also { it.initCause(this) }
}
// endregion

/** 이 예제에서 나온 줄만 남긴 스택 트레이스 */
fun ownFrames(failure: Throwable): String = failure.stackTraceToString().lines()
    .filter { "conc.testing" in it || "BOUNDARY" in it || "Exception" in it }
    .joinToString("\n") { it.replace("conc.testing.", "") }

fun main() = runBlocking<Unit> {
    try {
        bakeBread()
    } catch (failure: IllegalStateException) {
        println(ownFrames(failure))
    }
}
