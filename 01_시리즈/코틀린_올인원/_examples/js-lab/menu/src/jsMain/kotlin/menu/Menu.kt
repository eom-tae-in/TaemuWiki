@file:OptIn(ExperimentalJsExport::class)

package menu

// region cart
/** 메뉴 하나. 값은 원 */
@JsExport
data class MenuItem(val name: String, val price: Int)

@JsExport
class Cart {
    private val items = mutableListOf<MenuItem>()

    fun add(item: MenuItem) { items += item }

    @JsName("addMany")
    fun add(item: MenuItem, count: Int) { repeat(count) { items += item } }

    val total: Int get() = items.sumOf { it.price }
    val lines: List<MenuItem> get() = items

    suspend fun pay(): String = "${total}원을 냈어요"
}
// endregion

// region plain
fun secretDiscount(price: Int): Int = price / 2

@JsExport
fun discounted(price: Int, rate: Double = 0.1): Int = (price * (1 - rate)).toInt()
// endregion

// region big
@JsExport
fun orderNumber(): Long = 9_007_199_254_740_993
// endregion
