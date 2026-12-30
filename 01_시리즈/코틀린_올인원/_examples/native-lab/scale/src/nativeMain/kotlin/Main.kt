@file:OptIn(ExperimentalForeignApi::class)

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import platform.posix.getenv
import scale.SCALE_MAX_GRAMS

// region main
fun main() {
    val weight = weigh(slot = 1)
    println("${scaleName()}, 최대 ${SCALE_MAX_GRAMS}g")
    println("둘째 칸 ${weight?.grams}g, ${weight?.celsius}도")
    println("없는 칸 ${weigh(slot = 9)}")
    println("세 잔 ${totalGrams(intArrayOf(18, 19, 18))}g")
    println("지켜본 값 ${watch(times = 3)}")
}
// endregion

// region posix
fun home(): String = getenv("HOME")?.toKString() ?: "모름"
// endregion
