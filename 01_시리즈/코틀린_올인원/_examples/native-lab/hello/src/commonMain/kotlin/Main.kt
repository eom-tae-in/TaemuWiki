// region main
class Menu(val name: String, val price: Int)

fun total(menu: Menu, count: Int): Int = menu.price * count

fun main() {
    val latte = Menu("라떼", 5_000)
    println("${latte.name} 세 잔 ${total(latte, 3)}원")
}
// endregion
