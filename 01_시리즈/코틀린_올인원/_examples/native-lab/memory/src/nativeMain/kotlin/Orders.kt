// region screen
class Order(val number: Int, val lines: List<String>)

/** 화면이 새 주문을 받아 보려고 자기를 등록한다 */
object OrderFeed {
    private val screens = mutableListOf<Screen>()
    fun open(screen: Screen) { screens += screen }
    fun close(screen: Screen) { screens -= screen }
}

class Screen { val orders = List(1_000) { Order(it, listOf("라떼 $it")) } }
// endregion
