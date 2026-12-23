// 상태와 일회성 이벤트 — "저장했어요" 알림을 어디에 담을까
package conc.hot

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

// region screen
/** 화면을 켰다가 100ms에 끄고, 200ms에 다시 켠다. 그사이 150ms에 알림이 하나 생긴다 */
private suspend fun turnScreen(messages: Flow<String>, log: MutableList<String>, notify: suspend () -> Unit) = coroutineScope {
    val first = launch { messages.collect { log += "첫 화면: $it" } }
    delay(50.milliseconds)
    notify()
    delay(50.milliseconds)
    first.cancel()
    delay(50.milliseconds)
    notify()
    delay(50.milliseconds)
    val second = launch { messages.collect { log += "돌린 화면: $it" } }
    delay(50.milliseconds)
    second.cancel()
}
// endregion

// region three-ways
suspend fun byState(log: MutableList<String>) {
    val message = MutableStateFlow<String?>(null)
    turnScreen(message.filterNotNull(), log) { message.value = "저장했어요" }
}

suspend fun byShared(log: MutableList<String>) {
    val messages = MutableSharedFlow<String>()
    turnScreen(messages, log) { messages.emit("저장했어요") }
}

suspend fun byChannel(log: MutableList<String>) {
    val messages = Channel<String>(Channel.BUFFERED)
    turnScreen(messages.receiveAsFlow(), log) { messages.send("저장했어요") }
}
// endregion

// region as-state
data class Notice(val id: Int, val text: String)

data class EditorState(val text: String = "", val notices: List<Notice> = emptyList())

class EditorModel {
    private var nextId = 1
    private val _state = MutableStateFlow(EditorState())
    val state: StateFlow<EditorState> = _state.asStateFlow()

    fun save(text: String) {
        val notice = Notice(nextId++, "저장했어요")
        _state.update { it.copy(text = text, notices = it.notices + notice) }
    }

    fun noticeShown(id: Int) = _state.update { state -> state.copy(notices = state.notices.filterNot { it.id == id }) }
}
// endregion

// region show
suspend fun EditorModel.showNotices(log: MutableList<String>, screen: String): Nothing = state.collect { state ->
    val notice = state.notices.firstOrNull() ?: return@collect
    log += "$screen: ${notice.id}번 ${notice.text}"
    noticeShown(notice.id)
}
// endregion

suspend fun byConsumedState(log: MutableList<String>) = coroutineScope {
    val model = EditorModel()
    val first = launch { model.showNotices(log, "첫 화면") }
    delay(50.milliseconds)
    model.save("하나")
    delay(50.milliseconds)
    first.cancel()
    delay(50.milliseconds)
    model.save("둘")
    delay(50.milliseconds)
    val second = launch { model.showNotices(log, "돌린 화면") }
    delay(50.milliseconds)
    second.cancel()
    log += "남은 알림 ${model.state.value.notices.size}개"
}
