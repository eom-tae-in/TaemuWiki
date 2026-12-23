// 구독자가 받는 값 — StateFlow와 SharedFlow에 일찍 온 사람과 늦게 온 사람 (V25의 장면)
package conc.hot

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

// region state-late
suspend fun watchScore(log: MutableList<String>) = coroutineScope {
    val score = MutableStateFlow(0)
    val minji = launch { score.collect { log += "민지: $it" } }
    for (next in listOf(1, 1, 2)) {
        delay(100.milliseconds)
        log += "전광판: $next"
        score.value = next
    }
    delay(100.milliseconds)
    val junho = launch { score.collect { log += "준호: $it" } }
    delay(100.milliseconds)
    minji.cancel()
    junho.cancel()
}
// endregion

// region state-slow
suspend fun watchSlowly(log: MutableList<String>) = coroutineScope {
    val score = MutableStateFlow(0)
    val minji = launch { score.collect { log += "민지: $it"; delay(250.milliseconds) } }
    for (next in 1..4) {
        delay(100.milliseconds)
        log += "전광판: $next"
        score.value = next
    }
    delay(400.milliseconds)
    minji.cancel()
}
// endregion

// region chat
suspend fun chat(replay: Int, log: MutableList<String>) = coroutineScope {
    val messages = MutableSharedFlow<String>(replay)
    val minji = launch { messages.collect { log += "민지: $it" } }
    for (text in listOf("안녕", "안녕", "밥 먹자")) {
        delay(100.milliseconds)
        log += "보냄: $text"
        messages.emit(text)
    }
    delay(100.milliseconds)
    val junho = launch { messages.collect { log += "준호: $it" } }
    delay(100.milliseconds)
    log += "보냄: 갈게"
    messages.emit("갈게")
    delay(100.milliseconds)
    minji.cancel()
    junho.cancel()
}
// endregion
