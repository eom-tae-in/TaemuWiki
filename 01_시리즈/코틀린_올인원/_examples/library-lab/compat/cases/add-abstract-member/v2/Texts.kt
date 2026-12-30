interface AgoWords {
    fun justNow(): String
    fun hoursAgo(hours: Int): String
}

fun lineOf(words: AgoWords): String = words.hoursAgo(2)
