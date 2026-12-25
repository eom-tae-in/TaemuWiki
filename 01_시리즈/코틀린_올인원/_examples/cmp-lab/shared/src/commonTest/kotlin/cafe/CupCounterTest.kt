// 노트: 60-01.
package cafe

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test

// region test
@OptIn(ExperimentalTestApi::class)
class CupCounterTest {
    @Test
    fun addsACup() = runComposeUiTest {
        setContent { CupCounter("라떼") }

        onNodeWithText("한 잔 더").performClick()

        onNodeWithText("라떼 2잔").assertExists()
    }
}
// endregion
