@file:OptIn(ExperimentalWasmJsInterop::class)

// region before
actual fun oldDiscountLabel(price: Int, rate: Double): String =
    wholeWon(price * rate) + "원"

private fun wholeWon(amount: Double): String =
    js("amount.toLocaleString('ko-KR', { maximumFractionDigits: 0 })")
// endregion

actual fun withCommas(amount: Int): String =
    js("amount.toLocaleString('ko-KR')")
