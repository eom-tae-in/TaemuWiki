// 노트: 62-07_StateFlow가_반복_이벤트를_버리는_문제
package conc.cases

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

// region cart
class CartModel {
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun add() { _message.value = "담았어요" }
}
// endregion

// region clear-first
class ClearingCartModel {
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun add() {
        _message.value = null         // 지웠다가
        _message.value = "담았어요"    // 다시 넣으면 새 값이겠지?
    }
}
// endregion

// region shared
class SharedCartModel {
    private val _messages = MutableSharedFlow<String>()
    val messages: Flow<String> = _messages.asSharedFlow()

    suspend fun add() = _messages.emit("담았어요")
}
// endregion

// region numbered
data class Toast(val id: Int, val text: String)

class NumberedCartModel {
    private val _toasts = MutableStateFlow(emptyList<Toast>())
    val toasts: StateFlow<List<Toast>> = _toasts.asStateFlow()

    fun add() = _toasts.update { it + Toast(id = (it.lastOrNull()?.id ?: 0) + 1, "담았어요") }
    fun shown(toast: Toast) = _toasts.update { it - toast }
}
// endregion

// region press
/** 단추를 세 번 누르고, 화면에 뜬 알림을 모은다 */
suspend fun toastsAfterThreePresses(messages: Flow<String?>, press: suspend () -> Unit): List<String> = coroutineScope {
    val shown = mutableListOf<String>()
    val screen = launch { messages.filterNotNull().collect { shown += it } }
    repeat(3) { delay(100.milliseconds); press() }
    delay(100.milliseconds)
    screen.cancel()
    shown
}
// endregion
