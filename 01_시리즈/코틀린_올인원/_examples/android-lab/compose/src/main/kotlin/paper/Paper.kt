package paper

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposeNode

// 노트: 59-05. 화면 대신 글로 그리는 작은 도구. Text, Button, Column, Card가 안드로이드의 같은 이름 자리다.
class Node(val kind: String) {
    var onEdit: (String) -> Unit = {}
    var label = ""
        set(value) {
            onEdit("고치기 $field → $value")
            field = value
        }
    var onClick: () -> Unit = {}
    val children = mutableListOf<Node>()

    fun lines(depth: Int = 0): List<String> {
        val inside = children.flatMap { it.lines(if (kind == "root") 0 else depth + 1) }
        val shown = when (kind) {
            "text", "button" -> shown()
            else -> return inside
        }
        return listOf("  ".repeat(maxOf(0, depth - 1)) + shown) + inside
    }

    fun shown() = if (kind == "button") "[$label]" else label.ifEmpty { kind }

    fun find(label: String): Node? =
        if (this.label == label) this else children.firstNotNullOfOrNull { it.find(label) }
}

// region applier
class NodeApplier(root: Node, private val onEdit: (String) -> Unit) : AbstractApplier<Node>(root) {
    override fun insertTopDown(index: Int, instance: Node) = Unit
    override fun insertBottomUp(index: Int, instance: Node) {
        onEdit("넣기 ${instance.shown()}")
        instance.onEdit = onEdit
        current.children.add(index, instance)
    }

    override fun remove(index: Int, count: Int) {
        current.children.subList(index, index + count).forEach { onEdit("빼기 ${it.shown()}") }
        current.children.remove(index, count)
    }

    override fun move(from: Int, to: Int, count: Int) {
        onEdit("옮기기 $from → $to")
        current.children.move(from, to, count)
    }

    override fun onClear() = root.children.clear()
}
// endregion

// region text
@Composable
fun Text(text: String) {
    ComposeNode<Node, NodeApplier>(
        factory = { Node("text") },
        update = { set(text) { label = it } },
    )
}
// endregion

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

// 진짜 Column처럼 inline이다. 그래서 안쪽이 부른 쪽과 한 묶음으로 다시 실행된다.
@Composable
inline fun Column(content: @Composable () -> Unit) {
    ComposeNode<Node, NodeApplier>(
        factory = { Node("column") },
        update = {},
        content = content,
    )
}

// 진짜 Card처럼 inline이 아니다. 안쪽 람다가 따로 다시 실행된다.
@Composable
fun Card(content: @Composable () -> Unit) {
    ComposeNode<Node, NodeApplier>(
        factory = { Node("card") },
        update = {},
        content = content,
    )
}
