interface AgoWords {
    fun justNow(): String
    fun hoursAgo(hours: Int): String = "${hours}시간 전"
}

fun lineOf(words: AgoWords): String = words.hoursAgo(2)
