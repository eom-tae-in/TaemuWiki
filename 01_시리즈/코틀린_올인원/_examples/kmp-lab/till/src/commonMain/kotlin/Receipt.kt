// region receipt
fun receiptLine(name: String, price: String): String = "$name · $price"

fun announce(price: Int): String = describe(price)

fun describe(value: Any): String = "공통 코드가 고른 설명: $value"
// endregion
