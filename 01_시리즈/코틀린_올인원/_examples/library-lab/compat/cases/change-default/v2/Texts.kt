fun agoText(minutes: Int, short: Boolean = true): String =
    if (short) "${minutes}분" else "${minutes}분 전"
