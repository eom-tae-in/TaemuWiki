// 정답: 핫 스트림 (해설 해설_30_핫_스트림)
package exercise.hot

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlin.time.Duration.Companion.seconds

data class Todo(val title: String, val done: Boolean = false)

class TodoList {
    private val _todos = MutableStateFlow(emptyList<Todo>())
    val todos: StateFlow<List<Todo>> = _todos.asStateFlow()

    fun add(title: String): Unit = _todos.update { it + Todo(title) }

    fun toggle(title: String): Unit =
        _todos.update { todos -> todos.map { if (it.title == title) it.copy(done = !it.done) else it } }
}

fun progress(todos: StateFlow<List<Todo>>): Flow<String> =
    todos.map { list -> "${list.count { it.done }}/${list.size}" }.distinctUntilChanged()

class NewsBoard {
    private val _news = MutableSharedFlow<String>(replay = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val news: SharedFlow<String> = _news.asSharedFlow()

    fun post(text: String) {
        _news.tryEmit(text)
    }
}

class PriceServerDown : Exception("가격 서버가 멈췄어요")

sealed interface Price {
    data object Loading : Price

    data class Known(val won: Int) : Price

    data object Unavailable : Price
}

class PriceModel(prices: Flow<Int>, scope: CoroutineScope) {
    val price: StateFlow<Price> = prices
        .map<Int, Price> { Price.Known(it) }
        .catch { e -> if (e is PriceServerDown) emit(Price.Unavailable) else throw e }
        .stateIn(scope, SharingStarted.WhileSubscribed(3.seconds), Price.Loading)
}

data class Toast(val id: Int, val text: String)

class ToastQueue(private val limit: Int) {
    private val lastId = MutableStateFlow(0)
    private val _toasts = MutableStateFlow(emptyList<Toast>())
    val toasts: StateFlow<List<Toast>> = _toasts.asStateFlow()

    fun push(text: String) {
        val toast = Toast(lastId.updateAndGet { it + 1 }, text)
        _toasts.update { (it + toast).takeLast(limit) }
    }

    fun shown(id: Int): Unit = _toasts.update { toasts -> toasts.filterNot { it.id == id } }
}
