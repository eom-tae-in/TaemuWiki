package exercise.todo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TodoUiState(
    val loading: Boolean = true,
    val todos: List<Todo> = emptyList(),
    val offline: Boolean = false,
) {
    val waiting: Int get() = todos.count { it.waiting }
}

class TodoViewModel(private val todos: Todos) : ViewModel() {
    private val offline = MutableStateFlow(false)

    val uiState: StateFlow<TodoUiState> =
        combine(todos.all, offline) { all, offline -> TodoUiState(loading = false, all, offline) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodoUiState())

    init { sync() }

    fun add(title: String) {
        val trimmed = title.trim()
        if (trimmed.isNotEmpty()) change { todos.add(trimmed) }
    }

    fun toggle(id: String) = change { todos.toggle(id) }

    fun sync() = change {}

    private fun change(edit: suspend () -> Unit) {
        viewModelScope.launch {
            edit()
            offline.value = !todos.sync()
        }
    }
}
