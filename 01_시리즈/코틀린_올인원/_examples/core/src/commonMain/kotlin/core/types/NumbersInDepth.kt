// 노트: 10-05_숫자_타입_자세히_보기
package core.types

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

// region ranges
fun ranges(): List<Any> = listOf(
    Byte.MAX_VALUE, Short.MAX_VALUE, Int.MAX_VALUE, Long.MAX_VALUE,
    Int.SIZE_BITS, Long.SIZE_BITS,
)
// endregion

// region narrowing
fun narrowing(): List<Any> = listOf(
    130.toByte(),
    3_000_000_000L.toInt(),
    3.99.toInt(),
    (-3.99).toInt(),
    1e20.toInt(),
    Double.NaN.toInt(),
)
// endregion

// region rounding
fun rounding(): List<Any> = listOf(
    3.99.toInt(), 3.99.roundToInt(), 2.5.roundToInt(), (-2.5).roundToInt(), 4_000_000_000.4.roundToLong(),
)
// endregion

// region overflow
fun midpointWrong(low: Int, high: Int): Int = (low + high) / 2

fun midpoint(low: Int, high: Int): Int = low + (high - low) / 2

fun addOrNull(a: Int, b: Int): Int? {
    val sum = a.toLong() + b
    return if (sum in Int.MIN_VALUE..Int.MAX_VALUE) sum.toInt() else null
}

fun negationTrap(): Pair<Int, Int> = -Int.MIN_VALUE to abs(Int.MIN_VALUE)
// endregion

// region precision
fun precision(): List<Any> = listOf(
    0.1 + 0.2 == 0.3,
    abs((0.1 + 0.2) - 0.3) < 1e-9,
    0.5 + 0.25 == 0.75,
    16_777_216f + 1f == 16_777_216f,
    9_007_199_254_740_993L.toDouble().toLong(),
)
// endregion

// region special
fun special(): List<Any> = listOf(
    1.0 / 0.0 == Double.POSITIVE_INFINITY,
    (0.0 / 0.0).isNaN(),
    Double.NaN == Double.NaN,
    0.0 == -0.0,
)
// endregion

// region static-type-matters
fun sameAsDouble(a: Double, b: Double): Boolean = a == b

fun sameAsAny(a: Any, b: Any): Boolean = a == b
// endregion

// region unsigned
fun unsigned(): List<Any> = listOf(
    UInt.MAX_VALUE,
    (-1).toUInt(),
    0u - 1u,
    200.toUByte().toInt(),
    200.toByte().toInt(),
)
// endregion

// region literal-types
fun typeNames(values: List<Any>): List<String?> = values.map { it::class.simpleName }
// endregion
