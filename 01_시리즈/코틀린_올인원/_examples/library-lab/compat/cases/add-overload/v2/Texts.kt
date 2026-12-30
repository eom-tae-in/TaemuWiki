fun agoText(minutes: Int): String = agoText(minutes, short = false)

fun agoText(minutes: Int, short: Boolean): String =
    if (short) "${minutes}분" else "${minutes}분 전"
