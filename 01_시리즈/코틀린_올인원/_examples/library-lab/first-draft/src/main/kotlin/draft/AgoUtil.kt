package draft

// region draft
object AgoUtil {
    var justNow = 60L

    fun text(time: Long, isSeconds: Boolean, short: Boolean): String {
        val seconds = if (isSeconds) time else time / 1000
        if (seconds < justNow) return "방금 전"
        return "${seconds / 60}분" + if (short) "" else " 전"
    }

    fun dayText(short: Boolean, days: Long) =
        "${days}일" + if (short) "" else " 전"
}
// endregion
