import kotlin.math.floor

// region before
expect fun oldDiscountLabel(price: Int, rate: Double): String
// endregion

// region after
fun discountLabel(price: Int, rate: Double): String =
    withCommas(floor(price * rate).toInt()) + "원"

expect fun withCommas(amount: Int): String
// endregion
