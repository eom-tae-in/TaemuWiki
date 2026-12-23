// 노트: 62-06_runCatching이_취소를_삼키는_문제
package conc.cases

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.milliseconds

/** "전부"는 결과가 많아 오래 걸리고, 앱은 500ms까지만 기다린다 */
suspend fun findMenus(word: String): String = withTimeout(500.milliseconds) {
    delay(if (word == "전부") 2_000.milliseconds else 300.milliseconds)
    "$word 결과"
}

// region search
class SearchBox(private val scope: CoroutineScope, private val show: (String) -> Unit) {
    private var searching: Job? = null

    fun typed(word: String) {
        searching?.cancel()   // 앞 글자의 검색은 이제 필요 없다
        searching = scope.launch {
            runCatching { findMenus(word) }
                .onSuccess { show(it) }
                .onFailure { show("오류: ${it.message}") }
        }
    }
}
// endregion

class RethrowingSearchBox(private val scope: CoroutineScope, private val show: (String) -> Unit) {
    private var searching: Job? = null

    fun typed(word: String) {
        searching?.cancel()
        searching = scope.launch { searchRethrowing(word, show) }
    }
}

class CheckingSearchBox(private val scope: CoroutineScope, private val show: (String) -> Unit) {
    private var searching: Job? = null

    fun typed(word: String) {
        searching?.cancel()
        searching = scope.launch { searchChecking(word, show) }
    }
}

// region rethrow
suspend fun searchRethrowing(word: String, show: (String) -> Unit) {
    try {
        show(findMenus(word))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        show("오류: ${e.message}")
    }
}
// endregion

// region ensure-active
suspend fun searchChecking(word: String, show: (String) -> Unit) {
    runCatching { findMenus(word) }
        .onSuccess { show(it) }
        .onFailure {
            currentCoroutineContext().ensureActive()   // 내가 취소된 거라면 여기서 끝난다
            show("오류: ${it.message}")
        }
}
// endregion
