package cafe

import androidx.lifecycle.SavedStateHandle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent

// 노트: 59-11
@OptIn(ExperimentalCoroutinesApi::class)
class MenuFlowTest {
    private val log = mutableListOf<String>()
    private val menus = flowOf(listOf("라테", "바닐라라테", "모카"))

    // region searching
    @Test
    fun theListFollowsTheWord() = mainTest {
        val viewModel = MenuViewModel(menus, SavedStateHandle())
        backgroundScope.launch { viewModel.uiState.collect { log += "$it" } }
        runCurrent()

        viewModel.search("라테")
        runCurrent()

        assertEquals(
            listOf(
                "Loading",
                "Ready(names=[라테, 바닐라라테, 모카])",
                "Ready(names=[라테, 바닐라라테])",
            ),
            log,
        )
    }
    // endregion

    // region saved
    @Test
    fun theWordSurvivesTheProcess() = mainTest {
        val before = SavedStateHandle()
        MenuViewModel(menus, before).search("라테")

        val bag = before.savedStateProvider().saveState()
        val after = SavedStateHandle.createHandle(bag, null)

        assertEquals("라테", after.get<String>("query"))
    }
    // endregion
}
