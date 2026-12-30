@file:OptIn(ExperimentalForeignApi::class)

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.StableRef
import kotlinx.cinterop.alloc
import kotlinx.cinterop.asStableRef
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.refTo
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.toKString
import scale.Reading
import scale.scale_name
import scale.scale_read
import scale.scale_total
import scale.scale_watch

// region read
class Weight(val grams: Int, val celsius: Double)

/** 칸이 없으면 null. C의 숫자 약속은 여기서 끝난다 */
fun weigh(slot: Int): Weight? = memScoped {
    val out = alloc<Reading>()
    if (scale_read(slot, out.ptr) != 0) return null
    Weight(out.grams, out.celsius)
}
// endregion

// region string
fun scaleName(): String = scale_name()?.toKString() ?: "이름 없음"
// endregion

// region array
fun totalGrams(shots: IntArray): Int =
    if (shots.isEmpty()) 0 else scale_total(shots.refTo(0), shots.size)
// endregion

// region callback
fun watch(times: Int): List<Int> {
    val seen = mutableListOf<Int>()
    val owner = StableRef.create(seen)
    scale_watch(times, staticCFunction { grams, back ->
        back!!.asStableRef<MutableList<Int>>().get().add(grams)
    }, owner.asCPointer())
    owner.dispose()
    return seen
}
// endregion
