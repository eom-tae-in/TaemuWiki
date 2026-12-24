// 노트: 37-03_Instant·Clock_이전에_따른_변경 — 0.6 시절의 import를 그대로 두었다
package dates.errors

// region imports
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant

class Order(val orderedAt: Instant) // ❌ 컴파일 오류(DEPRECATION_ERROR)

fun order(clock: Clock): Order = Order(clock.now()) // ❌ 컴파일 오류(DEPRECATION_ERROR)
// endregion
