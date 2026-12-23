// 노트: 16-05_수신_객체_지정_람다
package core.extensions

// region before
fun buildWithArgument(block: (StringBuilder) -> Unit): String {
    val builder = StringBuilder()
    block(builder)
    return builder.toString()
}

val withArgument: String = buildWithArgument {
    it.append("안녕")
    it.append("!")
}
// endregion

// region smallest
fun buildWithReceiver(block: StringBuilder.() -> Unit): String {
    val builder = StringBuilder()
    builder.block()
    return builder.toString()
}

val withReceiver: String = buildWithReceiver {
    append("안녕")
    append("!")
}
// endregion

// region same-shape
fun interchangeable(): List<Int> {
    val asReceiver: String.(Int) -> Int = { extra -> length + extra }
    val asArgument: (String, Int) -> Int = asReceiver
    return listOf("다온".asReceiver(1), asReceiver("다온", 1), asArgument("다온", 1))
}
// endregion

// region reference
fun String.shout(): String = "$this!"

val shoutAll: List<String> = listOf("가", "나").map(String::shout)
// endregion

// region menu
class Menu {
    private val items = mutableListOf<String>()

    fun item(name: String, price: Int) {
        items += "$name $price"
    }

    fun print(): String = items.joinToString()
}

fun menu(block: Menu.() -> Unit): Menu = Menu().apply(block)

fun menuExample(): String = menu {
    item("라테", 4_500)
    for (size in listOf("작은", "큰")) item("$size 모카", 5_000)
}.print()
// endregion

// region leaking-outer
class Section(val title: String) {
    val children = mutableListOf<Section>()

    fun section(title: String, block: Section.() -> Unit = {}): Section =
        Section(title).apply(block).also { children += it }
}

fun outerIsVisible(): List<Int> {
    val root = Section("책")
    root.section("1장") {
        root.section("2장")
        section("1절")
    }
    return listOf(root.children.size, root.children.last().children.size)
}
// endregion
