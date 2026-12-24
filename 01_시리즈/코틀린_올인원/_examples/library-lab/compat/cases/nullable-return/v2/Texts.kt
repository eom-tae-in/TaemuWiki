fun agoText(minutes: Int): String? =
    if (minutes < 60) "${minutes}분 전" else null
