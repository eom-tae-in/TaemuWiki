// 노트: 60-02.
package cafe

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class OrderScreenTest {
    // region share
    @Test
    fun sharesTheOrder() = runComposeUiTest {
        val shared = mutableListOf<String>()
        setContent { OrderScreen(listOf("라떼"), share = shared::add) }

        onNodeWithText("주문 공유하기").performClick()

        assertEquals(listOf("라떼 2잔"), shared)
    }
    // endregion

    // region width
    @Test
    fun stacksOnAPhone() = runComposeUiTest {
        showBoard(width = 360.dp)

        assertTrue(topOf("모카") > topOf("라떼"))
    }

    @Test
    fun spreadsOnADesktop() = runComposeUiTest {
        showBoard(width = 900.dp)

        assertEquals(topOf("라떼"), topOf("모카"))
    }
    // endregion

    private fun ComposeUiTest.showBoard(width: Dp) = setContent {
        Box(Modifier.requiredSize(width, 400.dp)) { MenuBoard(listOf("라떼", "모카")) }
    }

    private fun ComposeUiTest.topOf(menu: String) = onNodeWithText(menu).getUnclippedBoundsInRoot().top
}
