fun agoText(minutes: Int, short: Boolean = false): String =
    if (short) "${minutes}분" else "${minutes}분 전"
