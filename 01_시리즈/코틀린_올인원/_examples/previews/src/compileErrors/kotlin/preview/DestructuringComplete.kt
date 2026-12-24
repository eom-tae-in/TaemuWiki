// 노트: 23-04_이름_기반_구조_분해
// 컴파일 옵션: -Xname-based-destructuring=complete
package preview.destructuring.errors

data class Order(val menu: String, val price: Int)

// region complete
fun readPair(pair: Pair<Int, Int>, order: Order) {
    val (price, menu) = order
    val [low, high] = pair
    val (start, end) = pair // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
}
// endregion
