package bangeum

import kotlin.math.roundToLong
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.DurationUnit

// region rounding
/** 2시간 40분을 `약 3시간 전`으로 적는다. */
@ExperimentalAgoApi
public fun Duration.toRoundedAgoText(): String =
    if (this < 1.hours) toAgoText()
    else "약 ${toDouble(DurationUnit.HOURS).roundToLong()}시간 전"
// endregion
