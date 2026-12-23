// 노트: 16-01_확장_함수
package core.extensions

// region util
object TextUtils {
    fun initials(name: String): String = name.split(" ").joinToString("") { it.take(1) }
}

val byUtil: String = TextUtils.initials("다온 하람")
// endregion

// region smallest
fun String.initials(): String = split(" ").joinToString("") { it.take(1) }

val byExtension: String = "다온 하람".initials()
// endregion

// region chain
fun String.masked(visible: Int = 2): String = take(visible) + "*".repeat((length - visible).coerceAtLeast(0))

fun nestedCall(name: String): String = masked2(TextUtils.initials(name))

fun chainedCall(name: String): String = name.initials().masked(visible = 1)

private fun masked2(text: String): String = text.masked(visible = 1)
// endregion

// region static-dispatch
open class Shape {
    open fun area(): Int = 0
}

class Square(val side: Int) : Shape() {
    override fun area(): Int = side * side
}

fun Shape.label(): String = "도형"

fun Square.label(): String = "정사각형"

fun dispatchExample(): List<String> {
    val square: Square = Square(3)
    val shape: Shape = square
    return listOf(
        square.label(),
        shape.label(),
        "${shape.area()}",
    )
}
// endregion

// region member-wins
class Ticket(val price: Int) {
    fun total(): Int = price
}

@Suppress("EXTENSION_SHADOWED_BY_MEMBER")
fun Ticket.total(): Int = price * 100

fun Ticket.total(count: Int): Int = price * count

fun memberWinsExample(): List<Int> = listOf(Ticket(10).total(), Ticket(10).total(3))
// endregion

// region public-only
class Account(private val balance: Int) {
    fun canPay(amount: Int): Boolean = amount <= balance
}

fun Account.canPayAll(amounts: List<Int>): Boolean = canPay(amounts.sum())
// endregion
