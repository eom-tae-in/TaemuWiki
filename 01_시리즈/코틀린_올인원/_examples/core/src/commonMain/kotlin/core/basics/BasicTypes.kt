// 노트: 09-03_기본_타입
package core.basics

import kotlin.math.roundToInt

// region type-names
fun typeOf(value: Int): String = "Int"
fun typeOf(value: Long): String = "Long"
fun typeOf(value: Double): String = "Double"
fun typeOf(value: Float): String = "Float"
fun typeOf(value: Char): String = "Char"
fun typeOf(value: String): String = "String"
fun typeOf(value: Boolean): String = "Boolean"
fun typeOf(value: UInt): String = "UInt"
// endregion

// region literals
fun literalTypes(): List<String> = listOf(
    typeOf(42),
    typeOf(3_000_000_000),
    typeOf(42L),
    typeOf(3.14),
    typeOf(3.14f),
    typeOf('가'),
    typeOf("가"),
    typeOf(3 > 2),
    typeOf(42u),
)
// endregion

// region conversions
fun wonToThousands(won: Int): Double = won.toDouble() / 1_000

fun droppedAndRounded(value: Double): Pair<Int, Int> = Pair(value.toInt(), value.roundToInt())

fun squeezedIntoByte(value: Int): Byte = value.toByte()
// endregion

// region mixed
fun mixedTypes(): List<String> = listOf(
    typeOf(1 + 2L),
    typeOf(1 + 2.0),
    typeOf(1 / 2),
    typeOf('A' + 1),
)
// endregion

// region parse
fun parseQuantity(input: String): Int? = input.trim().toIntOrNull()
// endregion

// region chars
fun nextLetter(letter: Char): Char = letter + 1

fun digitByCode(digit: Char): Int = digit.code

fun digitByValue(digit: Char): Int = digit.digitToInt()
// endregion

// region unsigned
fun signedAndUnsigned(byte: Byte): Pair<Int, UByte> = Pair(byte.toInt(), byte.toUByte())

fun belowZero(count: UInt): UInt = count - 1u
// endregion

// region averages
fun wrongAverage(sum: Int, count: Int): Double = (sum / count).toDouble()

fun average(sum: Int, count: Int): Double = sum.toDouble() / count
// endregion

// region too-late
fun literalProduct(): Long = 100_000_000 * 30

fun convertedTooLate(price: Int, count: Int): Long = (price * count).toLong()

fun convertedFirst(price: Int, count: Int): Long = price.toLong() * count
// endregion
