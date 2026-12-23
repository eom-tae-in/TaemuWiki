// 07-02 코틀린의 역사 — 같은 함수를 세 시기의 문법으로 쓴다. 셋 다 지금 컴파일되고 결과가 같다
package core.intro

// region delivery
sealed class Delivery {
    class Shipped(val daysLeft: Int) : Delivery()
    object Arrived : Delivery()
}
// endregion

// region style-1-0
/** 1.0(2016)에도 있던 문법만 썼다. */
fun message10(load: () -> Delivery): String {
    val delivery = load()
    return when (delivery) {
        is Delivery.Shipped ->
            if (delivery.daysLeft == 0) "오늘 도착해요" else "${delivery.daysLeft}일 남았어요"
        is Delivery.Arrived -> "도착했어요"
    }
}
// endregion

// region style-1-3
/** 1.3(2018)부터: when의 괄호 안에서 바로 변수를 만든다. */
fun message13(load: () -> Delivery): String =
    when (val delivery = load()) {
        is Delivery.Shipped ->
            if (delivery.daysLeft == 0) "오늘 도착해요" else "${delivery.daysLeft}일 남았어요"
        is Delivery.Arrived -> "도착했어요"
    }
// endregion

// region style-2-2
/** 2.2.0(2025)부터 안정: 갈래에 추가 조건(가드)을 붙인다. */
fun message22(load: () -> Delivery): String =
    when (val delivery = load()) {
        is Delivery.Shipped if delivery.daysLeft == 0 -> "오늘 도착해요"
        is Delivery.Shipped -> "${delivery.daysLeft}일 남았어요"
        is Delivery.Arrived -> "도착했어요"
    }
// endregion
