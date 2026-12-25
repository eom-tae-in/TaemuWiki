// 노트: 60-08.
package cafe

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class MenuPreviewTest {
    // region samples
    @Test
    fun drawsEverySample() = runComposeUiTest {
        var menus by mutableStateOf(emptyList<String>())
        setContent { MenuBoard(menus) }

        for (sample in MenuSamples().values) {
            menus = sample
            sample.firstOrNull()?.let { onNodeWithText(it).assertExists() }
        }
    }
    // endregion
}
