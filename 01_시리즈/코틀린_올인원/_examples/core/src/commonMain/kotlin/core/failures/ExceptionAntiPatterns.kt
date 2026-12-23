// 예외 처리 안티패턴 (노트 19-07_예외_처리_안티패턴)
package core.failures

// region swallow
fun totalSwallowing(cells: List<String>): Int {
    var total = 0
    for (cell in cells) {
        try {
            total += cell.toInt()
        } catch (e: Exception) {
        }
    }
    return total
}

data class Total(val sum: Int, val skipped: List<String>)

fun totalReporting(cells: List<String>): Total {
    val (numbers, broken) = cells.partition { it.toIntOrNull() != null }
    return Total(numbers.sumOf { it.toInt() }, broken)
}
// endregion

// region too-wide
class Coupon(val percent: Int)

fun discountHidingBug(price: Int, coupons: Map<String, Coupon>, code: String): Int = try {
    price - price * coupons.getValue(code).percent / 100
} catch (e: Exception) {
    price
}

fun discount(price: Int, coupons: Map<String, Coupon>, code: String): Int {
    val coupon = coupons[code] ?: return price
    return price - price * coupon.percent / 100
}
// endregion

// region control-flow
fun indexByException(items: List<String>, wanted: String): Int {
    var index = 0
    try {
        while (items[index] != wanted) index++
    } catch (e: IndexOutOfBoundsException) {
        return -1
    }
    return index
}

fun indexPlainly(items: List<String>, wanted: String): Int = items.indexOf(wanted)
// endregion

// region lost-cause
class SaveFailedException(message: String, cause: Throwable? = null) : Exception(message, cause)

fun saveLosingCause(text: String): Int = try {
    text.toInt()
} catch (e: NumberFormatException) {
    throw SaveFailedException("저장 실패")
}

fun saveKeepingCause(text: String): Int = try {
    text.toInt()
} catch (e: NumberFormatException) {
    throw SaveFailedException("저장 실패: '$text'", e)
}
// endregion
