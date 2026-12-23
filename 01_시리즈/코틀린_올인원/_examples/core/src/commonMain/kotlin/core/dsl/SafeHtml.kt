// 노트: 21-03_@DslMarker로_수신_객체_제한
package core.dsl

// region leak
fun leaked(): String = html {
    ul {
        li {
            +"김밥"
            ul { li { +"참치" } }
        }
    }
}
// endregion

// region marker
@DslMarker
@Target(AnnotationTarget.CLASS, AnnotationTarget.TYPE)
annotation class SheetDsl

@SheetDsl
class Sheet {
    private val lines = mutableListOf<String>()

    fun line(text: String) { lines += text }

    fun section(title: String, block: Section.() -> Unit) {
        lines += Section(title).apply(block).lines()
    }

    fun lines(): List<String> = lines.toList()
}
// endregion

// region marked-section
@SheetDsl
class Section(private val title: String) {
    private val items = mutableListOf<String>()

    fun item(text: String) { items += "  - $text" }

    fun lines(): List<String> = listOf(title) + items
}

fun sheet(block: Sheet.() -> Unit): List<String> = Sheet().apply(block).lines()
// endregion

// region explicit
val planned: List<String> = sheet {
    section("준비물") {
        item("우산")
        this@sheet.line("비가 오면 실내로")
    }
}
// endregion

// region foreign
fun Sheet.memo(block: @SheetDsl StringBuilder.() -> Unit) = line(buildString(block))
// endregion

// region plain-lambda
val counted: List<String> = sheet {
    section("간식") {
        listOf("귤", "빵").forEach { item(it) }
    }
}
// endregion
