import java.text.NumberFormat
import java.util.Locale

// region before
actual fun oldDiscountLabel(price: Int, rate: Double): String =
    NumberFormat.getIntegerInstance(Locale.KOREA).format(price * rate) + "원"
// endregion

actual fun withCommas(amount: Int): String =
    NumberFormat.getIntegerInstance(Locale.KOREA).format(amount)
