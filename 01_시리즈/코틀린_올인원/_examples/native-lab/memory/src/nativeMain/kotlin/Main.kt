@file:OptIn(NativeRuntimeApi::class, ExperimentalStdlibApi::class)

import kotlin.native.runtime.GC
import kotlin.native.runtime.NativeRuntimeApi
import kotlin.time.measureTime

// region busy
/** 오백만 잔을 만들고 마지막 십만 잔만 들고 있는다 */
fun busyDay(): Int {
    val recent = ArrayDeque<Order>()
    repeat(5_000_000) { number ->
        recent.addLast(Order(number, listOf("라떼")))
        if (recent.size > 100_000) recent.removeFirst()
    }
    return recent.sumOf { it.lines.size }
}
// endregion

fun main() {
    val time = measureTime { check(busyDay() == 100_000) }
    println("$time")
    GC.lastGCInfo?.let { println("수집 ${it.epoch + 1}번") }
}
