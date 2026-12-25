// 노트: 60-02, 60-06.
import androidx.compose.ui.window.ComposeViewport
import cafe.OrderScreen
import kotlinx.browser.window

// region main
fun main() = ComposeViewport {
    OrderScreen(listOf("라떼", "모카", "녹차"), share = { window.alert(it) })
}
// endregion
