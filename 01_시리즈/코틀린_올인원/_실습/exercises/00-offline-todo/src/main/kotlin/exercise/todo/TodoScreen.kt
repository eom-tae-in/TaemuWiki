package exercise.todo

import androidx.compose.runtime.Composable
import exercise.todo.paper.Text

/** 5단계. 상태를 받아 그리기만 해요. 적고 있는 글만 여기서 기억해요. */
@Composable
fun TodoScreen(
    ui: TodoUiState,
    onAdd: (String) -> Unit,
    onToggle: (String) -> Unit,
    onSync: () -> Unit,
) {
    Text("TODO: 5단계")
}
