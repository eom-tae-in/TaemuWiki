// 노트: 60-03. 기기의 언어를 바꿔 보려고 JVM에서만 돌린다.
package cafe

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.MissingResourceException
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@OptIn(ExperimentalTestApi::class)
class WelcomeTest {
    private val original = Locale.getDefault()

    @AfterTest
    fun restore() = Locale.setDefault(original)

    // region language
    @Test
    fun koreanIsTheDefault() = welcomeIn(Locale.KOREAN, count = 1) {
        onNodeWithText("새벽 님, 어서 오세요").shown()
        onNodeWithText("1잔").shown()
    }

    @Test
    fun englishCountsOneAndMany() {
        welcomeIn(Locale.ENGLISH, count = 1) { onNodeWithText("1 cup").shown() }
        welcomeIn(Locale.ENGLISH, count = 2) { onNodeWithText("2 cups").shown() }
    }

    @Test
    fun frenchFallsBackToTheDefault() = welcomeIn(Locale.FRENCH, count = 2) {
        onNodeWithText("주문하기").shown()
    }
    // endregion

    // region file
    @Test
    fun readsTheMenuFile() = runBlocking {
        assertEquals(mapOf("라떼" to 4500, "모카" to 5000), loadMenu())
    }

    @Test
    fun wrongPathFailsWhenItRuns() {
        assertFailsWith<MissingResourceException> {
            runBlocking { cafe.res.Res.readBytes("files/menus.csv") }
        }
    }
    // endregion

    private fun SemanticsNodeInteraction.shown() = assertIsDisplayed()

    private fun welcomeIn(locale: Locale, count: Int, check: ComposeUiTest.() -> Unit) {
        Locale.setDefault(locale)
        runComposeUiTest {
            setContent { Welcome("새벽", count) }
            check()
        }
    }
}
