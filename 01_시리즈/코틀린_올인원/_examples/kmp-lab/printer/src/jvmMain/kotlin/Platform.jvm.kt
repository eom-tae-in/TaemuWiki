// region actual
import java.text.NumberFormat
import java.util.Locale

actual val deviceName: String =
    "Java ${System.getProperty("java.specification.version")}"

actual fun won(amount: Int): String =
    NumberFormat.getIntegerInstance(Locale.KOREA).format(amount) + "원"
// endregion
