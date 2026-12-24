// 노트: 49-03. JUnit으로 확인할 작은 규칙들.
package cafe

fun shippingFee(total: Int): Int = if (total >= 30_000) 0 else 3_000

enum class Size(val extra: Int) { SMALL(0), MEDIUM(500), LARGE(1_000) }

fun latte(size: Size): Int = 4_500 + size.extra

class Cart {
    private val menus = mutableListOf<String>()
    val size: Int get() = menus.size

    fun add(menu: String) {
        menus += menu
    }

    fun first(): String? = menus.firstOrNull()
}
