package paper

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposeNode

// 노트: 59-05. 화면 대신 글로 그리는 작은 도구. 여기 있는 셋이 안드로이드의 Text, Button, Column 자리다.
class Node(val kind: String) {
    var label = ""
    var onClick: () -> Unit = {}
    val children = mutableListOf<Node>()

    fun lines(depth: Int = 0): List<String> {
        val inside = children.flatMap { it.lines(if (kind == "root") 0 else depth + 1) }
        val shown = when (kind) {
            "text" -> label
            "button" -> "[$label]"
            else -> return inside
        }
        return listOf("  ".repeat(maxOf(0, depth - 1)) + shown) + inside
    }

    fun find(label: String): Node? =
        if (this.label == label) this else children.firstNotNullOfOrNull { it.find(label) }
}

class NodeApplier(root: Node) : AbstractApplier<Node>(root) {
    override fun insertTopDown(index: Int, instance: Node) = Unit
    override fun insertBottomUp(index: Int, instance: Node) = current.children.add(index, instance)
    override fun remove(index: Int, count: Int) = current.children.remove(index, count)
    override fun move(from: Int, to: Int, count: Int) = current.children.move(from, to, count)
    override fun onClear() = root.children.clear()
}

@Composable
fun Text(text: String) {
    ComposeNode<Node, NodeApplier>(
        factory = { Node("text") },
        update = { set(text) { label = it } },
    )
}

@Composable
fun Button(label: String, onClick: () -> Unit) {
    ComposeNode<Node, NodeApplier>(
        factory = { Node("button") },
        update = {
            set(label) { this.label = it }
            set(onClick) { this.onClick = it }
        },
    )
}

@Composable
fun Column(content: @Composable () -> Unit) {
    ComposeNode<Node, NodeApplier>(
        factory = { Node("column") },
        update = {},
        content = content,
    )
}
