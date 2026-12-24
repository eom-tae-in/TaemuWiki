// 노트: 40-10_JVM_백엔드_코드_생성(심화)
package interop.compiled

// region pay
sealed interface Pay
data class Card(val number: String) : Pay
data class Points(val amount: Int) : Pay
data object Cash : Pay

fun label(pay: Pay): String = when (pay) {
    is Card -> "카드"
    is Points -> "포인트"
    is Cash -> "현금"
}
// endregion

// region guard
fun labelWithGuard(pay: Pay): String = when (pay) {
    is Points if pay.amount == 0 -> "빈 포인트"
    is Card -> "카드"
    is Points -> "포인트"
    is Cash -> "현금"
}
// endregion

// region text
fun receipt(menu: String, price: Int): String = "$menu ${price}원"
// endregion

// region sam
fun later(menu: String): Runnable = Runnable { println(menu) }
// endregion
