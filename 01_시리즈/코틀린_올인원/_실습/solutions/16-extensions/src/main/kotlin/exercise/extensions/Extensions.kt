// 실습 정답: 확장과 수신 객체 (안내 실습_16_확장과_수신_객체, 해설 해설_16_확장과_수신_객체)
package exercise.extensions

fun String.hideEmail(): String {
    val at = indexOf('@')
    return if (at <= 0) this else "${first()}***${substring(at)}"
}

class Clock(var hour: Int, var minute: Int)

private const val MINUTES_PER_DAY = 24 * 60

var Clock.minutesOfDay: Int
    get() = hour * 60 + minute
    set(value) {
        val inDay = value.mod(MINUTES_PER_DAY)
        hour = inDay / 60
        minute = inDay % 60
    }

open class Shape {
    open fun kind(): String = "도형"
}

class Square : Shape() {
    override fun kind(): String = "정사각형"
}

class Circle : Shape() {
    override fun kind(): String = "원"
}

fun kinds(shapes: List<Shape>): List<String> = shapes.map { it.kind() }

fun <T> List<T>?.secondToLastOrNull(): T? = this?.getOrNull(size - 2)

class Invoice {
    private val items = mutableListOf<Pair<String, Int>>()
    private var discounts = 0

    fun item(name: String, price: Int) {
        items += name to price
    }

    fun discount(amount: Int) {
        discounts += amount
    }

    override fun toString(): String {
        val total = (items.sumOf { it.second } - discounts).coerceAtLeast(0)
        return items.joinToString("") { (name, price) -> "$name $price\n" } + "합계 $total"
    }
}

fun invoice(block: Invoice.() -> Unit): Invoice = Invoice().apply(block)

class Member(val name: String) {
    var level: Int = 0
    var greeting: String = ""
}

fun register(name: String?, log: MutableList<String>): Member? =
    name?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.let(::Member)
        ?.apply {
            level = 1
            greeting = "${this.name}님 환영해요"
        }
        ?.also { log += "가입 ${it.name}" }

interface Words {
    fun hello(): String
    fun bye(): String
}

context(words: Words)
fun greet(name: String): String = "${words.hello()}, $name"

context(words: Words)
fun visit(name: String): List<String> = listOf(greet(name), "${words.bye()}, $name")

fun visitAll(languages: List<Words>, name: String): List<String> =
    languages.flatMap { words -> context(words) { visit(name) } }
