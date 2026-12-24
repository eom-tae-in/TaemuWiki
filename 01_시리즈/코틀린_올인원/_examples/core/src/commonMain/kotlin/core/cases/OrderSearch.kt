// 노트: 62-13_리스트보다_느린_시퀀스
package core.cases

class SearchedOrder(val guest: String, val total: Int)

// region page
/** 검색 결과 화면: 몇 건, 모두 얼마, 앞의 열 건 */
class OrderPage(
    val count: Int,
    val total: Int,
    val firstTen: List<SearchedOrder>,
)

fun page(found: Sequence<SearchedOrder>) = OrderPage(
    count = found.count(),
    total = found.sumOf { it.total },
    firstTen = found.take(10).toList(),
)
// endregion

fun page(found: List<SearchedOrder>): OrderPage =
    OrderPage(found.size, found.sumOf { it.total }, found.take(10))

// region search
class OrderSearch(private val orders: List<SearchedOrder>) {
    var looked = 0   // 주문을 몇 번 들여다봤는지
        private set

    private fun matches(order: SearchedOrder, word: String): Boolean {
        looked++
        return word in order.guest.trim()
    }

    fun byList(word: String): OrderPage =
        page(orders.filter { matches(it, word) })

    fun bySequence(word: String): OrderPage =
        page(orders.asSequence().filter { matches(it, word) })
}
// endregion
