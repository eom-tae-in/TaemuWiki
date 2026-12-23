// 노트: 12-01_함수_선언_기초
package core.functions

// region declaration
fun deliveryFee(distanceKm: Int, isMember: Boolean): Int {
    val base = 3_000 + distanceKm * 500
    return if (isMember) base / 2 else base
}
// endregion

// region single-expression
fun square(number: Int): Int = number * number

fun half(number: Int) = number / 2.0         // 타입을 안 적으면 Double로 추론된다
// endregion

// region unit
fun addLine(lines: MutableList<String>, text: String) {      // 반환 타입 Unit이 생략됐다
    lines += "- $text"
}

fun unitIsAValue(): String {
    val result: Unit = addLine(mutableListOf(), "우유")
    return result.toString()
}
// endregion

// region parameters-are-val
class Basket(var count: Int)

fun addOne(basket: Basket) {
    basket.count += 1                        // 같은 객체의 속을 바꾼다. 부른 쪽에도 보인다
}
// endregion

// region several-results
data class OrderSummary(val subtotal: Int, val fee: Int) {
    val total: Int get() = subtotal + fee
}

fun summarize(prices: List<Int>, distanceKm: Int): OrderSummary {
    val subtotal = prices.sum()
    val fee = if (subtotal >= 30_000) 0 else deliveryFee(distanceKm, isMember = false)
    return OrderSummary(subtotal, fee)
}
// endregion

// region command-query
class Account(var balance: Int) {
    fun canPay(amount: Int): Boolean = balance >= amount     // 묻기만 한다

    fun pay(amount: Int) {                                   // 바꾸기만 한다
        require(canPay(amount)) { "잔액이 부족해요: $balance" }
        balance -= amount
    }
}
// endregion
