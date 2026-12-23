// 노트: 10-01_타입이_하는_일
package core.types

// region loose
fun transferLoose(from: String, to: String, amount: String): String =
    "$from → $to: ${amount}원"
// endregion

// region strict
class Account(val owner: String)

fun transfer(from: Account, to: Account, amount: Int): String =
    "${from.owner} → ${to.owner}: ${amount}원"
// endregion

// region compile-vs-run
fun discounted(price: Int, percent: Int): Int {
    require(percent in 0..100) { "할인율은 0~100이어야 해요: $percent" }
    return price - price * percent / 100
}
// endregion

// region type-as-document
fun findMenu(name: String): Int? = when (name) {
    "라테" -> 4_500
    "차" -> 4_000
    else -> null
}

fun priceLabel(name: String): String {
    val price = findMenu(name) ?: return "$name: 메뉴에 없어요"
    return "$name: ${price}원"
}
// endregion
