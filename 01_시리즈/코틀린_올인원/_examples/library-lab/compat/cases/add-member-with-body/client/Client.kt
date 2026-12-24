object Cat : AgoWords {
    override fun justNow(): String = "방금이다냥"
}

fun run(): String = lineOf(Cat)
