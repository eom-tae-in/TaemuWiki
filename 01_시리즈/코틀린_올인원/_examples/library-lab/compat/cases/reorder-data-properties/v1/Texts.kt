data class Elapsed(val days: Int, val hours: Int)

fun latest(): Elapsed = Elapsed(days = 2, hours = 5)
