interface AgoWords {
    fun justNow(): String
}

fun lineOf(words: AgoWords): String = words.justNow()
