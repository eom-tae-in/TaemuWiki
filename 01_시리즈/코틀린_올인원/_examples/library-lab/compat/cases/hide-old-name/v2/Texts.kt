@Deprecated("toAgoText를 써요", level = DeprecationLevel.HIDDEN)
fun agoText(minutes: Int): String = toAgoText(minutes)

fun toAgoText(minutes: Int): String = "${minutes}분 전"
