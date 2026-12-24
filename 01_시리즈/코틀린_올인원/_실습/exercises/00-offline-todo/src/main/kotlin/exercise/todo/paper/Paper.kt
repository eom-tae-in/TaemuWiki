package exercise.todo.paper

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposeNode

// 화면 대신 글로 그리는 작은 도구예요. 고치지 않아도 돼요.
// Text, Button, TextField, Column이 안드로이드의 같은 이름 자리예요.
class Node(val kind: String) {
    var label = ""
    var onClick: () -> Unit = {}
    var onType: (String) -> Unit = {}
    val children = mutableListOf<Node>()

    fun lines(): List<String> = listOfNotNull(shown()) + children.flatMap { it.lines() }

    fun find(kind: String, label: String): Node? =
        if (this.kind == kind && this.label == label) this
        else children.firstNotNullOfOrNull { it.find(kind, label) }

    fun findField(): Node? = if (kind == "field") this else children.firstNotNullOfOrNull { it.findField() }

    private fun shown(): String? = when (kind) {
        "text" -> label
        "button" -> "[$label]"
        "field" -> "( $label )"
        else -> null
    }
}

class NodeApplier(root: Node) : AbstractApplier<Node>(root) {
    override fun insertTopDown(index: Int, instance: Node) = Unit
    override fun insertBottomUp(index: Int, instance: Node) = current.children.add(index, instance)
    override fun remove(index: Int, count: Int) = current.children.remove(index, count)
    override fun move(from: Int, to: Int, count: Int) = current.children.move(from, to, count)
    override fun onClear() = root.children.clear()
}

@Composable
fun Text(text: String) = ComposeNode<Node, NodeApplier>(
    factory = { Node("text") },
    update = { set(text) { label = it } },
)

@Composable
fun Button(label: String, onClick: () -> Unit) = ComposeNode<Node, NodeApplier>(
    factory = { Node("button") },
    update = {
        set(label) { this.label = it }
        set(onClick) { this.onClick = it }
    },
)

@Composable
fun TextField(value: String, onValueChange: (String) -> Unit) = ComposeNode<Node, NodeApplier>(
    factory = { Node("field") },
    update = {
        set(value) { label = it }
        set(onValueChange) { onType = it }
    },
)

@Composable
inline fun Column(content: @Composable () -> Unit) = ComposeNode<Node, NodeApplier>(
    factory = { Node("column") },
    update = {},
    content = content,
)
