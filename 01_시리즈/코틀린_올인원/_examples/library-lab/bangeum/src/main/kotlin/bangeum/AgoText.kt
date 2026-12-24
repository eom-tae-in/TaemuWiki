package bangeum

import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

// region duration
/**
 * 이만큼 지난 일을 `3분 전`처럼 적는다.
 *
 * 가장 큰 단위 하나만 쓰고 나머지는 버린다. 5시간 50분은 `5시간 전`이다.
 *
 * @throws IllegalArgumentException 음수일 때. 앞으로의 일은 적지 못한다.
 * @sample bangeum.samples.showAgo
 * @see AgoFormat
 */
public fun Duration.toAgoText(
    format: AgoFormat = AgoFormat.Default,
): String = format.format(this)
// endregion

// region instant
/** [clock]의 지금과 견준다. 테스트에서는 멈춘 시계를 넘긴다. */
public fun Instant.toAgoText(
    format: AgoFormat = AgoFormat.Default,
    clock: Clock = Clock.System,
): String = format.format(clock.now() - this)
// endregion
