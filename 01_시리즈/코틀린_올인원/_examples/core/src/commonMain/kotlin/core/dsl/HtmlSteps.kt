// 노트: 21-02_타입_안전한_빌더
package core.dsl

// region text
fun menuText(title: String, foods: List<String>): String =
    "<h1>$title</h1><ul>" + foods.joinToString("") { "<li>$it</li>" } + "</ul>"
// endregion

// region by-hand
class Box(val name: String) {
    val children = mutableListOf<Box>()
}

fun byHand(): Box {
    val list = Box("ul")
    list.children += Box("li")
    list.children += Box("li")
    return list
}
// endregion

// region with-block
fun box(name: String, block: Box.() -> Unit = {}): Box = Box(name).apply(block)

fun Box.child(name: String, block: Box.() -> Unit = {}) {
    children += box(name, block)
}

val byBlock: Box = box("ul") {
    child("li")
    child("li")
}
// endregion
