// 노트: 16-99_확장과_수신_객체_복습
package core.extensions

// region quiz-dispatch
open class Drink {
    open fun name(): String = "음료"
}

class Tea : Drink() {
    override fun name(): String = "차"
}

fun Drink.tag(): String = "음료/${name()}"

fun Tea.tag(): String = "차/${name()}"

fun quizDispatch(): List<String> {
    val drinks: List<Drink> = listOf(Drink(), Tea())
    return drinks.map { it.tag() } + Tea().tag()
}
// endregion

// region quiz-this
class Outer(val size: Int) {
    fun String.measure(): Int = length * size

    fun quiz(): List<Int> = with(listOf(1, 2)) { listOf(size, this@Outer.size, "가나다".measure()) }
}
// endregion

// region report
class Report {
    private val lines = mutableListOf<String>()

    fun line(text: String) {
        lines += text
    }

    fun section(title: String, block: Report.() -> Unit) {
        line("[$title]")
        Report().apply(block).lines.forEach { line("  $it") }
    }

    override fun toString(): String = lines.joinToString("\n")
}

fun report(block: Report.() -> Unit): String = Report().apply(block).toString()

class Labels(val currency: String)

context(labels: Labels)
fun Int.money(): String = "$this${labels.currency}"

fun List<Int>.sumOrNull(): Int? = takeIf { it.isNotEmpty() }?.sum()

fun salesReport(sales: Map<String, List<Int>>): String = context(Labels("원")) {
    report {
        for ((day, amounts) in sales) {
            section(day) { line(amounts.sumOrNull()?.money() ?: "쉬는 날") }
        }
    }
}
// endregion
