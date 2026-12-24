data class Elapsed(
    val days: Int,
    val hours: Int,
    @IntroducedAt("1.1") val minutes: Int = 0,
)
