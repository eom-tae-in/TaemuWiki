// 노트: 60-04.
package cafe

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class CafeAppTest {
    // region stack
    @Test
    fun openingAMenuPushesAScreen() = runComposeUiTest {
        val screens = mutableStateListOf<Screen>(MenuList)
        setContent { CafeApp(screens) }

        tap("라떼")
        assertEquals(listOf(MenuList, MenuDetail("라떼")), screens.toList())

        tap("뒤로")
        assertEquals(listOf<Screen>(MenuList), screens.toList())
    }
    // endregion

    // region fresh
    @Test
    fun leavingAScreenForgetsItsCups() = runComposeUiTest {
        setContent { CafeApp() }

        tap("라떼")
        tap("라떼 1잔")
        tap("뒤로")
        tap("라떼")

        onNodeWithText("라떼 1잔").assertExists()
    }
    // endregion

    // region covered
    @Test
    fun aCoveredScreenKeepsItsCups() = runComposeUiTest {
        val screens = mutableStateListOf(MenuList, MenuDetail("라떼"))
        setContent { CafeApp(screens) }
        tap("라떼 1잔")

        screens += MenuDetail("모카")
        tap("뒤로")

        onNodeWithText("라떼 2잔").assertExists()
    }
    // endregion

    // region restore
    @Test
    fun reopeningReturnsToTheSameScreen() {
        val beforeClosing = SaveableStateRegistry(restoredValues = null) { true }
        var saved = emptyMap<String, List<Any?>>()
        openWith(beforeClosing) {
            tap("모카")
            saved = beforeClosing.performSave()
        }

        openWith(SaveableStateRegistry(saved) { true }) {
            onNodeWithText("모카 1잔").assertExists()
        }
    }
    // endregion

    // region last
    @Test
    fun theFirstScreenStays() {
        val screens = mutableListOf<Screen>(MenuList)
        screens.back()
        assertEquals(listOf<Screen>(MenuList), screens)
    }
    // endregion

    private fun openWith(registry: SaveableStateRegistry, check: ComposeUiTest.() -> Unit) =
        runComposeUiTest {
            setContent {
                CompositionLocalProvider(LocalSaveableStateRegistry provides registry) { CafeApp() }
            }
            check()
        }

    private fun ComposeUiTest.tap(text: String) {
        onNodeWithText(text).performClick()
        waitForIdle()
    }
}
