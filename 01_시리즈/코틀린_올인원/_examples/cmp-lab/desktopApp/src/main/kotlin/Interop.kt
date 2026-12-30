// 노트: 60-05. 창을 잠깐 띄워 Swing과 Compose가 섞인 모습을 기록하고 닫는다.
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.awt.ComposePanel
import cafe.HtmlNotice
import java.awt.BorderLayout
import java.awt.Component
import java.awt.Container
import javax.swing.JButton
import javax.swing.JEditorPane
import javax.swing.JFrame
import javax.swing.SwingUtilities

// region panel
fun composeIn(frame: JFrame, content: @Composable () -> Unit) {
    val panel = ComposePanel()
    panel.setContent(content)

    frame.add(JButton("Swing 단추"), BorderLayout.NORTH)
    frame.add(panel, BorderLayout.CENTER)
}
// endregion

private var left by mutableIntStateOf(3)

fun main() {
    val frame = JFrame("카페")
    onSwing {
        composeIn(frame) { HtmlNotice("<b>라떼</b> ${left}잔 남았어요") }
        frame.setBounds(40, 40, 300, 160)
        frame.isVisible = true
    }
    val first = report(frame)
    onSwing { left-- }
    val second = report(frame)
    println("같은 JEditorPane인가: ${first === second}")
    onSwing { frame.dispose() }
}

private fun report(frame: JFrame): JEditorPane {
    Thread.sleep(1_000)
    lateinit var pane: JEditorPane
    onSwing {
        pane = frame.findAll().filterIsInstance<JEditorPane>().single()
        val shown = pane.document.getText(0, pane.document.length).trim()
        println("${pane.pathFromCompose()} : $shown")
    }
    return pane
}

private fun Container.findAll(): List<Component> =
    components.flatMap { listOf(it) + ((it as? Container)?.findAll() ?: emptyList()) }

private fun Component.pathFromCompose() =
    generateSequence(this) { it.parent.takeUnless { _ -> it is ComposePanel } }
        .map { it.javaClass.simpleName }
        .toList().reversed().joinToString(" > ")

private fun onSwing(action: () -> Unit) = SwingUtilities.invokeAndWait(action)
