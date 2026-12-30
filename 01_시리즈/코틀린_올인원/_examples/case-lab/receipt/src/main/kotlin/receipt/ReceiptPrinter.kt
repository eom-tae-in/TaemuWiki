// 노트: 62-03. 다른 팀이 만든 영수증 라이브러리
package receipt

import price.discounted
import price.discountedThin

// region receipt
class ReceiptPrinter(private val menuPrice: Int) {
    fun line(): String = "할인가 ${discounted(10) { menuPrice }}원"
}
// endregion

class ThinReceiptPrinter(private val menuPrice: Int) {
    fun line(): String = "할인가 ${discountedThin(10) { menuPrice }}원"
}
