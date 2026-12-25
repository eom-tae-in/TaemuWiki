// 노트: 60-04.
package cafe

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.compose.serialization.serializers.SnapshotStateListSerializer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable

// region screens
@Serializable
sealed interface Screen : NavKey

@Serializable
data object MenuList : Screen

@Serializable
data class MenuDetail(val menu: String) : Screen
// endregion

// region app
@Composable
fun CafeApp(screens: MutableList<Screen> = rememberScreens()) = NavDisplay(
    backStack = screens,
    entryDecorators = listOf(
        rememberSaveableStateHolderNavEntryDecorator(),
        rememberViewModelStoreNavEntryDecorator(),
    ),
    entryProvider = entryProvider {
        entry<MenuList> { Menus(open = { screens += MenuDetail(it) }) }
        entry<MenuDetail> { Cups(it.menu, back = screens::back) }
    },
)
// endregion

// region back
fun MutableList<Screen>.back() {
    if (size > 1) removeLastOrNull()
}
// endregion

// region remember
@Composable
fun rememberScreens(): SnapshotStateList<Screen> =
    rememberSerializable(serializer = SnapshotStateListSerializer()) {
        mutableStateListOf(MenuList)
    }
// endregion

@Composable
private fun Menus(open: (String) -> Unit) = Column {
    listOf("라떼", "모카").forEach { menu ->
        BasicText(menu, Modifier.clickable { open(menu) })
    }
}

// region viewmodel
class CupsViewModel : ViewModel() {
    val cups: StateFlow<Int>
        field = MutableStateFlow(1)

    fun add() = cups.update { it + 1 }
}

@Composable
private fun Cups(menu: String, back: () -> Unit) {
    val model = viewModel { CupsViewModel() }
    val cups by model.cups.collectAsStateWithLifecycle()

    Column {
        BasicText("$menu ${cups}잔", Modifier.clickable { model.add() })
        BasicText("뒤로", Modifier.clickable(onClick = back))
    }
}
// endregion
