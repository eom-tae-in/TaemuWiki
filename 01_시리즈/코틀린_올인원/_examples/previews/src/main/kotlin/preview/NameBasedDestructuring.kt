// 노트: 23-04_이름_기반_구조_분해
package preview.destructuring

// region order
data class Order(val menu: String, val price: Int, val memo: String = "")
// endregion

// region trouble
fun swapped(order: Order): String {
    val (price, menu) = order
    return "메뉴 $menu, 값 $price"
}
// endregion

// region by-name
fun byName(order: Order): String {
    (val price, val menu) = order
    return "메뉴 $menu, 값 $price"
}
// endregion

// region rename
fun renamed(order: Order): String {
    (val name = menu, var total = price) = order
    total += 500
    return "$name $total"
}
// endregion

// region by-position
fun half(range: Pair<Int, Int>): Int {
    val [start, end] = range
    return (start + end) / 2
}
// endregion

// region loops
fun lines(orders: List<Order>, stock: Map<String, Int>): List<String> = buildList {
    for ((val menu, val memo) in orders) add("$menu: $memo")
    for ([name, count] in stock) add("$name ${count}개")
}

fun prices(orders: List<Order>): List<Int> = orders.map { (val price) -> price }
// endregion

// region any-class
class Room(val width: Int, val height: Int) {
    val area: Int get() = width * height
}

val Room.label: String get() = "$width×$height"

fun describe(room: Room): String {
    (val area, val label) = room
    return "$label = $area"
}
// endregion
