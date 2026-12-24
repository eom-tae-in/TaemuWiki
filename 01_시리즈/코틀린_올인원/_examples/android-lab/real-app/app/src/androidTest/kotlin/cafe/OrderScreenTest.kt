package cafe

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// region screen-test
class OrderScreenTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun aCupCanBeOrdered() {
        var ordered = false
        rule.setContent {
            OrderScreen(OrderUiState(cups = 1), {}, { ordered = true }, {})
        }
        rule.onNodeWithText("주문").performClick()

        assertTrue(ordered)
    }
}
// endregion
