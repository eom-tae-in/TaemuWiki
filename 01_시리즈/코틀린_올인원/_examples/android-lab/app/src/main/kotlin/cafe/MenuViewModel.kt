package cafe

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

// region ui-state
sealed interface MenuUiState {
    data object Loading : MenuUiState
    data class Ready(val names: List<String>) : MenuUiState
}
// endregion

// region menu
class MenuViewModel(
    menus: Flow<List<String>>,
    saved: SavedStateHandle,
) : ViewModel() {
    private val query = saved.getMutableStateFlow("query", "")

    val uiState: StateFlow<MenuUiState> =
        combine(menus, query) { names, word ->
            MenuUiState.Ready(names.filter { word in it })
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            initialValue = MenuUiState.Loading,
        )

    fun search(word: String) {
        query.value = word
    }
}
// endregion
