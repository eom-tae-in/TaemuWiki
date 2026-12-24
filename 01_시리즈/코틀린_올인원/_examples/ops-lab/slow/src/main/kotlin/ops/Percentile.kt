package ops

import kotlin.math.ceil
import kotlin.time.Duration

// region percentile
/** 느린 쪽부터 세지 않고, 빠른 쪽부터 [percent]%째에 선 사람의 시간이다. */
fun percentile(times: List<Duration>, percent: Int): Duration {
    val place = ceil(times.size * percent / 100.0).toInt()
    return times.sorted()[place.coerceAtLeast(1) - 1]
}
// endregion

fun average(times: List<Duration>): Duration = times.reduce(Duration::plus) / times.size

// region share
/** [share]만큼을 [times]배 빠르게 하면 전체는 몇 배 빨라질까 */
fun overallSpeedup(share: Double, times: Double): Double =
    1 / ((1 - share) + share / times)
// endregion
