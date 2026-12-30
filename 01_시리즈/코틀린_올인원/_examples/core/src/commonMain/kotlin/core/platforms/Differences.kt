// 노트: 39-02_언어_보장과_플랫폼_차이
package core.platforms

// region numbers
fun priceText(price: Double): String = "$price"
fun rateText(rate: Float): String = "$rate"
fun isWhole(value: Any): Boolean = value is Int
fun isFraction(value: Any): Boolean = value is Double
// endregion

// region bounds
fun fromArray(scores: IntArray, index: Int): String =
    try { "${scores[index]}" } catch (_: IndexOutOfBoundsException) { "범위 밖" }

fun fromList(scores: List<Int>, index: Int): String =
    try { "${scores[index]}" } catch (_: IndexOutOfBoundsException) { "범위 밖" }
// endregion

// region names
class Ticket

fun nameOf(value: Any): String? = value::class.simpleName
fun looksOf(value: Any): String = value.toString().substringBefore("@")
// endregion

// region safe
/** 자릿수를 직접 정하면 어디서나 같은 글자가 나온다 */
fun wonText(price: Double): String = "${price.toLong()}원"

/** 0인지 먼저 보면 어디서나 같은 결과가 나온다 */
fun shareOrNull(total: Int, people: Int): Int? = if (people == 0) null else total / people
// endregion
