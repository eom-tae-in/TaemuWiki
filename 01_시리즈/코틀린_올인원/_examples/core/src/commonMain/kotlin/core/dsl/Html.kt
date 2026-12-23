// 노트: 21-02_타입_안전한_빌더
package core.dsl

// region use
fun menuPage(title: String, foods: List<String>): String = html {
    h1 { +title }
    ul {
        for (food in foods) li { +food }
    }
    a(href = "/map") { +"오는 길" }
}
// endregion

// region tag
sealed interface Node

internal class Text(val value: String) : Node

abstract class Tag(
    internal val name: String,
    internal val attributes: Map<String, String> = emptyMap(),
) : Node {
    internal val children = mutableListOf<Node>()

    operator fun String.unaryPlus() { children += Text(this) }

    protected fun <T : Tag> add(tag: T, block: T.() -> Unit) {
        children += tag.apply(block)
    }
}
// endregion

// region render
private fun Node.render(): String = when (this) {
    is Text -> value.escaped()
    is Tag -> {
        val head = attributes.entries.joinToString("") { (key, value) -> " $key=\"${value.escaped()}\"" }
        "<$name$head>" + children.joinToString("") { it.render() } + "</$name>"
    }
}

private fun String.escaped(): String =
    replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
// endregion

// region tags
class Body : Tag("body") {
    fun h1(block: H1.() -> Unit) = add(H1(), block)
    fun ul(block: Ul.() -> Unit) = add(Ul(), block)
    fun a(href: String, block: A.() -> Unit) = add(A(href), block)
}

class Ul : Tag("ul") {
    fun li(block: Li.() -> Unit) = add(Li(), block)
}

class H1 : Tag("h1")
class Li : Tag("li")
class A(href: String) : Tag("a", mapOf("href" to href))

fun html(block: Body.() -> Unit): String = Body().apply(block).render()
// endregion
