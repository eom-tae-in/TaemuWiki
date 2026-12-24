data class Elapsed(val hours: Int, val days: Int)

fun latest(): Elapsed = Elapsed(days = 2, hours = 5)
