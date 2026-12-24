// region jvm
import java.text.NumberFormat
import java.util.Locale

actual fun won(amount: Int): String =
    NumberFormat.getIntegerInstance(Locale.KOREA).format(amount) + "원"
// endregion
