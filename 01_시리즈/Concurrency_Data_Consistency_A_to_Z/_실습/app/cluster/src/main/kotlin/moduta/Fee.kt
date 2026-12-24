package moduta

import java.time.*

/** 27장의 요금 규칙. 시계도 DB도 부르지 않아서, 같은 입력이면 언제나 같은 답이에요. */
// #region rule
data class FeeRule(
    val version: Int,
    val free: Duration,       // 무료 시간
    val block: Duration,      // 부과 구간의 길이
    val price: Int,           // 구간마다 받는 돈
)

fun blocks(
    rule: FeeRule, started: Instant, returned: Instant?, asOf: Instant,
): Int {
    if (returned != null)
        require(returned >= started) { "RETURNED_BEFORE_START" }
    val end = if (returned == null) asOf else minOf(asOf, returned)
    val over = Duration.between(started + rule.free, end)
    if (over <= Duration.ZERO) return 0
    val begun = (over.toNanos() - 1) / rule.block.toNanos() + 1
    return begun.toInt()                              // 시작된 구간까지
}
// #endregion

@JvmField val RULE_1 = FeeRule(1, Duration.ofMinutes(60), Duration.ofMinutes(10), 200)
