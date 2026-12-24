// 노트: 23-04_이름_기반_구조_분해
// 컴파일 옵션: -Xname-based-destructuring=name-mismatch
package preview.destructuring.errors

data class Order(val menu: String, val price: Int)

// region mismatch
fun read(order: Order) {
    val (menu, price) = order
    println("$menu $price")
}

fun readSwapped(order: Order) {
    val (price, menu) = order // ⚠️ 컴파일 경고(DESTRUCTURING_SHORT_FORM_NAME_MISMATCH)
    println("$menu $price")
}
// endregion
