package exercise.todo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import exercise.todo.paper.Button
import exercise.todo.paper.Column
import exercise.todo.paper.Text
import exercise.todo.paper.TextField

@Composable
fun TodoScreen(
    ui: TodoUiState,
    onAdd: (String) -> Unit,
    onToggle: (String) -> Unit,
    onSync: () -> Unit,
) = Column {
    AddRow(onAdd)
    when {
        ui.loading -> Text("불러오는 중")
        ui.todos.isEmpty() -> Text("할 일이 없어요")
        else -> ui.todos.forEach { todo -> key(todo.id) { TodoRow(todo, onToggle) } }
    }
    if (ui.offline) {
        Text("연결이 끊겼어요. 안 보낸 것 ${ui.waiting}개")
        Button("다시 맞추기", onSync)
    }
}

@Composable
private fun AddRow(onAdd: (String) -> Unit) {
    var draft by rememberSaveable { mutableStateOf("") }
    TextField(draft, onValueChange = { draft = it })
    Button("추가") {
        onAdd(draft)
        draft = ""
    }
}

@Composable
private fun TodoRow(todo: Todo, onToggle: (String) -> Unit) {
    val mark = if (todo.done) "✓" else "○"
    val waiting = if (todo.waiting) " …" else ""
    Button("$mark ${todo.title}$waiting") { onToggle(todo.id) }
}
