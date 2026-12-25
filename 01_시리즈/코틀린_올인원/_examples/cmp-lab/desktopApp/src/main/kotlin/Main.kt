// 노트: 60-02.
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import cafe.OrderScreen
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection

// region main
fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "카페") {
        OrderScreen(listOf("라떼", "모카"), share = ::copyToClipboard)
    }
}

fun copyToClipboard(order: String) {
    val clipboard = Toolkit.getDefaultToolkit().systemClipboard
    clipboard.setContents(StringSelection(order), null)
}
// endregion
