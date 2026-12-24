package cafe

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import paper.Button
import paper.Column
import paper.Text

// region route
@Composable
fun OrderRoute(viewModel: OrderViewModel) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    OrderScreen(
        ui = ui,
        onAddCup = viewModel::addCup,
        onOrder = viewModel::order,
        onMessageShown = viewModel::messageShown,
    )
}
// endregion

// region screen
@Composable
fun OrderScreen(
    ui: OrderUiState,
    onAddCup: () -> Unit,
    onOrder: () -> Unit,
    onMessageShown: () -> Unit,
) = Column {
    Text("라테 ${ui.cups}잔")
    Button("한 잔 더", onAddCup)
    if (ui.canOrder) Button("주문", onOrder)
    if (ui.sending) Text("보내는 중")
    if (ui.message != null) Button(ui.message, onMessageShown)
}
// endregion
