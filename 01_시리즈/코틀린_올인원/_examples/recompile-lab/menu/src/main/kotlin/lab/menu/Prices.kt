package lab.menu

// region prices
fun priceOf(name: String): Int = if (name == "라테") 5_000 else 4_500

fun discount(price: Int, rate: Int = 10): Int = price * (100 - rate) / 100
// endregion
