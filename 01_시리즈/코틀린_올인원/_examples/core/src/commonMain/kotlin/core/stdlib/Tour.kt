// 노트: 35-01_표준_라이브러리_패키지_지도
package core.stdlib

import kotlin.math.hypot
import kotlin.random.Random
import kotlin.time.Duration.Companion.minutes

// region by-hand
fun mostOrderedByHand(orders: List<String>): String? {
    val counts = mutableMapOf<String, Int>()
    for (order in orders) counts[order] = (counts[order] ?: 0) + 1
    var best: String? = null
    var bestCount = 0
    for ((order, count) in counts) if (count > bestCount) {
        best = order
        bestCount = count
    }
    return best
}
// endregion

// region with-library
fun mostOrdered(orders: List<String>): String? =
    orders.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
// endregion

// region packages
fun delivery(east: Double, north: Double, menu: List<String>): String {
    val distance = hypot(east, north)
    val gift = menu.random(Random(7))
    return "$gift 하나 더, ${distance}km, ${30.minutes} 안에"
}
// endregion
