package bangeum

import kotlin.time.Duration.Companion.seconds

// region deprecated
/** [seconds]초 지난 일을 적는다. */
@Deprecated(
    message = "단위가 보이게 Duration을 받아요. 2.0에서 사라져요.",
    replaceWith = ReplaceWith(
        "seconds.seconds.toAgoText()",
        "kotlin.time.Duration.Companion.seconds",
    ),
    level = DeprecationLevel.WARNING,
)
public fun agoText(seconds: Long): String = seconds.seconds.toAgoText()
// endregion
