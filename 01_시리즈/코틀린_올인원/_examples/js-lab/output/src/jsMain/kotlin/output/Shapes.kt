package output

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

// region menu
class Menu(val name: String, val price: Int) {
    fun total(count: Int, discount: Int = 0): Int = price * count - discount
}

fun neverCalled(menu: Menu): String = "아무도 부르지 않아요: ${menu.name}"
// endregion

// region sum
fun sum(menus: List<Menu>): Int = menus.sumOf { it.total(1) }
// endregion

// region bell
suspend fun bell(wait: suspend () -> Unit): String {
    wait()
    return "딩동"
}
// endregion

// region main
fun main() {
    val menus = listOf(Menu("라떼", 5000), Menu("케이크", 6500))
    println(sum(menus))
    ::bell.startCoroutine({}, Continuation(EmptyCoroutineContext) { println(it.getOrThrow()) })
}
// endregion
