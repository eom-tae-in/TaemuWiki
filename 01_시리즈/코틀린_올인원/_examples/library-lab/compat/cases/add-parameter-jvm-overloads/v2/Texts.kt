@JvmOverloads
fun agoText(minutes: Int = 1, short: Boolean = false): String =
    if (short) "${minutes}분" else "${minutes}분 전"
