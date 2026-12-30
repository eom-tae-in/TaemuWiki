// 노트: 25-99_코루틴_기초_복습
package conc.coroutines

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.coroutines.CoroutineContext

// region quiz-order
suspend fun quizOrder(): List<String> {
    val log = mutableListOf<String>()
    coroutineScope {
        launch {
            log += "가"
            delay(100)
            log += "나"
        }
        log += "다"
        delay(50)
        log += "라"
    }
    log += "마"
    return log
}
// endregion

// region quiz-time
suspend fun quizTime(): Int = coroutineScope {
    val first = async { delay(100); 1 }
    val second = async { delay(200); first.await() + 1 }
    delay(150)
    second.await() + 1
}
// endregion

// region quiz-fail
suspend fun quizFail(log: MutableList<String>): String = try {
    coroutineScope {
        launch { delay(50); log += "저장" }
        launch { delay(100); error("끊김") }
        launch { delay(150); log += "전송" }
        "성공"
    }
} catch (e: IllegalStateException) {
    "실패: ${e.message}"
}
// endregion

// region board
class PhotoMissing(name: String) : Exception("$name 사진이 없어요")

interface LostAndFound {
    suspend fun notice(): String

    suspend fun items(): List<String>

    suspend fun photo(item: String): String
}

suspend fun loadBoard(office: LostAndFound): String = coroutineScope {
    val notice = async { office.notice() }
    val lines = office.items()
        .map { item -> async { "$item(${photoOrBlank(office, item)})" } }
        .awaitAll()
    "${notice.await()} | ${lines.joinToString()}"
}

private suspend fun photoOrBlank(office: LostAndFound, item: String): String = try {
    office.photo(item)
} catch (_: PhotoMissing) {
    "사진 없음"
}

class BoardScreen(private val office: LostAndFound, context: CoroutineContext) : AutoCloseable {
    private val scope = CoroutineScope(context + SupervisorJob())
    var text = "불러오는 중"
        private set

    fun open() {
        scope.launch { text = loadBoard(office) }
    }

    override fun close() = scope.cancel()
}
// endregion
