// region jvm
import java.text.NumberFormat
import java.util.Locale

fun jvmWon(amount: Int): String =
    NumberFormat.getIntegerInstance(Locale.KOREA).format(amount) + "원"
// endregion

// region overload
fun describe(value: Int): String = "JVM 코드가 고른 설명: $value"
// endregion
