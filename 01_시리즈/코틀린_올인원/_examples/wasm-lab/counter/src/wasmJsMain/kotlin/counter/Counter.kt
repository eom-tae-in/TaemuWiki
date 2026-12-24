package counter

// region counter
class Menu(val name: String, val price: Int)

fun total(price: Int, count: Int): Int = price * count
fun totalOf(menu: Menu, count: Int): Int = total(menu.price, count)

fun main() {
    println(totalOf(Menu("라떼", 5_000), 3))
}
// endregion
