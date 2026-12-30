// 노트: 40-06_자바_프로젝트의_코틀린_전환
package interop.moving

// region item
data class Item(val name: String, val price: Int)
// endregion

// region literal
fun literalSummary(items: List<Item>): String {
    var total = 0
    var gift: String? = null
    for (item in items) {
        if (item.price == 0) {
            if (gift == null) gift = item.name
        } else {
            total += item.price
        }
    }
    if (gift != null) return total.toString() + "원, 사은품 " + gift
    return total.toString() + "원"
}
// endregion

// region kotlin
fun summary(items: List<Item>): String {
    val total = items.sumOf { it.price }
    val gift = items.firstOrNull { it.price == 0 }?.name
    return if (gift == null) "${total}원" else "${total}원, 사은품 $gift"
}
// endregion
