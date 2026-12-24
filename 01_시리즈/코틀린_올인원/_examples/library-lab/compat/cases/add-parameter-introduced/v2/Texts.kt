fun agoText(
    minutes: Int,
    @IntroducedAt("1.1") short: Boolean = false,
): String =
    if (short) "${minutes}분" else "${minutes}분 전"
