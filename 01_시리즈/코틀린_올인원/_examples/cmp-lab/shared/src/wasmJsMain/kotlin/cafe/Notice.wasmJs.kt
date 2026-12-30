// 노트: 60-05.
package cafe

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.HtmlElementView
import kotlinx.browser.document
import org.w3c.dom.HTMLIFrameElement

// region actual
@Composable
actual fun HtmlNotice(html: String, modifier: Modifier) = HtmlElementView(
    factory = { sandboxedFrame() },
    modifier = modifier,
    update = { frame -> frame.srcdoc = html },
)

private fun sandboxedFrame(): HTMLIFrameElement {
    val frame = document.createElement("iframe") as HTMLIFrameElement
    frame.setAttribute("sandbox", "")
    frame.style.border = "none"
    return frame
}
// endregion
