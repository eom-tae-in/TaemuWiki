// 노트: 13-08_sealed_클래스와_닫힌_계층
package core.classes.errors

// region sealed-rules
sealed interface Payment {
    data class Card(val number: String) : Payment
    data object Cash : Payment
    data class Point(val amount: Int) : Payment
}

fun receipt(payment: Payment): String = when (payment) { // ❌ 컴파일 오류(NO_ELSE_IN_WHEN)
    is Payment.Card -> "카드"
    Payment.Cash -> "현금"
}

fun local() {
    class Coupon : Payment // ❌ 컴파일 오류(SEALED_SUPERTYPE_IN_LOCAL_CLASS)
}
// endregion
