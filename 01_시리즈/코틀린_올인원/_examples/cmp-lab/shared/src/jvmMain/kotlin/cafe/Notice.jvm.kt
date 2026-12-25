// 노트: 60-05.
package cafe

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import javax.swing.JEditorPane

// region actual
@Composable
actual fun HtmlNotice(html: String, modifier: Modifier) = SwingPanel(
    factory = { JEditorPane("text/html", "").apply { isEditable = false } },
    modifier = modifier,
    update = { pane -> pane.text = html },
)
// endregion
