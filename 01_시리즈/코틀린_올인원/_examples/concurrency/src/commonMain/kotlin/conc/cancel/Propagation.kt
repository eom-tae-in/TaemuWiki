// 노트: 27-04_코루틴_예외_전파, 27-05_SupervisorJob과_supervisorScope
package conc.cancel

import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext

// region morning
class Offline(what: String) : Exception("$what 연결 안 됨")

private fun CoroutineScope.showCards(log: MutableList<String>) {
    launch(CoroutineName("날씨")) {
        delay(100)
        throw Offline("날씨")
    }
    launch(CoroutineName("뉴스")) {
        delay(200)
        log += "뉴스: 보여 줌"
    }
}

suspend fun morningTogether(log: MutableList<String>) = coroutineScope { showCards(log) }

suspend fun morningApart(log: MutableList<String>) = supervisorScope { showCards(log) }
// endregion

// region morning-caller
suspend fun openMorning(log: MutableList<String>, show: suspend (MutableList<String>) -> Unit) {
    val handler = CoroutineExceptionHandler { _, error -> log += "처리기: ${error.message}" }
    try {
        withContext(handler) { show(log) }
        log += "화면 완성"
    } catch (e: Offline) {
        log += "화면 포기: ${e.message}"
    }
}
// endregion

// region try-around-launch
suspend fun tryAroundLaunch(): List<String> {
    val log = mutableListOf<String>()
    try {
        coroutineScope {
            try {
                launch { throw Offline("지도") }
                log += "launch는 바로 돌아옴"
            } catch (_: Offline) {
                log += "안쪽 catch"
            }
        }
    } catch (_: Offline) {
        log += "바깥 catch"
    }
    return log
}
// endregion

// region async-no-await
suspend fun asyncWithoutAwait(): String = try {
    coroutineScope {
        async { delay(10); throw Offline("지도") }
        delay(1_000)
        "await를 안 했으니 몰라요"
    }
} catch (e: Offline) {
    "await 없이도 실패: ${e.message}"
}
// endregion

// region async-await-caught
suspend fun awaitInsideTry(log: MutableList<String>): String = coroutineScope {
    val map = async<String> { throw Offline("지도") }
    val text = try {
        map.await()
    } catch (_: Offline) {
        log += "잡았다"
        "지도 없이"
    }
    text
}
// endregion

// region partial
suspend fun loadCards(names: List<String>, load: suspend (String) -> String): List<String> = supervisorScope {
    names
        .map { name -> async { load(name) } }
        .map { card ->
            try {
                card.await()
            } catch (e: Offline) {
                "(${e.message})"
            }
        }
}
// endregion

// region only-direct
suspend fun onlyDirectChildren(): List<String> {
    val log = mutableListOf<String>()
    val handler = CoroutineExceptionHandler { _, error -> log += "처리기: ${error.message}" }
    withContext(handler) {
        supervisorScope {
            launch {
                launch { delay(10); throw Offline("손자") }
                launch { delay(20); log += "손자의 형제" }
            }
            launch { delay(30); log += "자식의 형제" }
        }
    }
    return log
}
// endregion

// region wrong-place
suspend fun supervisorInWrongPlace(): List<String> {
    val log = mutableListOf<String>()
    val handler = CoroutineExceptionHandler { _, error -> log += "처리기: ${error.message}" }
    CoroutineScope(currentCoroutineContext()).launch(SupervisorJob() + handler) {
        launch { delay(10); throw Offline("첫째") }
        launch { delay(20); log += "둘째" }
    }.join()
    return log
}
// endregion

// region long-lived
class NewsScreen(scope: CoroutineScope, private val log: MutableList<String>) {
    private val handler = CoroutineExceptionHandler { _, error -> log += "알림: ${error.message}" }
    private val screenScope = CoroutineScope(scope.coroutineContext + SupervisorJob() + handler)

    fun refresh(section: String, fails: Boolean) = screenScope.launch {
        delay(10)
        if (fails) throw Offline(section)
        log += "$section 새로고침"
    }
}

suspend fun useNewsScreen(): List<String> = coroutineScope {
    val log = mutableListOf<String>()
    val screen = NewsScreen(this, log)
    screen.refresh("경제", fails = true).join()
    screen.refresh("문화", fails = false).join()
    log
}
// endregion
