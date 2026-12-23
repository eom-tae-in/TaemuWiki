// 노트: 09-01_프로그램의_기본_구조 §4
// region cafe
package cafe

import kotlin.math.roundToInt

const val TAX_RATE = 0.1

class Order(val item: String, val price: Int)

fun main() {
    val order = Order("라테", 4_500)
    println(receiptLine(order))
}

/** 부가세를 더한 영수증 한 줄을 돌려줘요. */
fun receiptLine(order: Order): String {
    val total = (order.price * (1 + TAX_RATE)).roundToInt() // 원 단위로 반올림
    return "${order.item} ${total}원"
}
// endregion
