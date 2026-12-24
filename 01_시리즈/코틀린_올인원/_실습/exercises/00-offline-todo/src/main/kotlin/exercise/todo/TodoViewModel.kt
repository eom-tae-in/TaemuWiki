package exercise.todo

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.StateFlow

data class TodoUiState(
    val loading: Boolean = true,
    val todos: List<Todo> = emptyList(),
    val offline: Boolean = false,
) {
    val waiting: Int get() = todos.count { it.waiting }
}

/** 4단계. 만들어지자마자 한 번 맞추고, 고칠 때마다 또 맞춰요. */
class TodoViewModel(private val todos: Todos) : ViewModel() {
    val uiState: StateFlow<TodoUiState> get() = TODO("4단계: 목록과 연결 상태를 합쳐요")

    /** 앞뒤 빈칸은 떼고, 빈 글이면 아무 일도 하지 않아요. */
    fun add(title: String): Unit = TODO("4단계")

    fun toggle(id: String): Unit = TODO("4단계")

    fun sync(): Unit = TODO("4단계")
}
