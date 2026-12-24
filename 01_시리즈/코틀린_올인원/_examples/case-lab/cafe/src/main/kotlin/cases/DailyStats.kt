// 노트: 62-14. 숫자만 다루는 코드가 객체를 쏟아낸다.
package cases

/** 하루치 판매. menu는 0부터 menuCount 전까지다 */
class Sales(val menus: IntArray, val prices: IntArray, val menuCount: Int)

// region boxed
/** 메뉴마다 얼마나 팔렸는지 더하고, 가장 많이 팔린 금액을 찾는다 */
fun bestTotal(sales: Sales): Int {
    val totals = mutableMapOf<Int, Int>()
    for (i in sales.menus.indices) {
        totals.merge(sales.menus[i], sales.prices[i], Int::plus)
    }
    var best: Int? = null
    for (total in totals.values) {
        if (best == null || total > best) best = total
    }
    return best ?: 0
}
// endregion

// region fixed
fun bestTotalUnboxed(sales: Sales): Int {
    val totals = IntArray(sales.menuCount)
    for (i in sales.menus.indices) {
        totals[sales.menus[i]] += sales.prices[i]
    }
    return totals.maxOrNull() ?: 0
}
// endregion

// region places
/** 상자가 생기는 자리들. 하나씩 재 보려고 나눠 두었다 */
object BoxingPlaces {
    fun list(count: Int): List<Int> = List(count) { it + 1_000 }
    fun typedArray(count: Int): Array<Int> = Array(count) { it + 1_000 }
    fun intArray(count: Int): IntArray = IntArray(count) { it + 1_000 }

    fun nullable(count: Int): Int? {
        var last: Int? = null
        repeat(count) { last = it + 1_000 }
        return last
    }

    fun throughGeneric(count: Int): Int {
        var sum = 0
        repeat(count) { sum += same(it + 1_000) }
        return sum
    }

    private fun <T> same(value: T): T = value
}
// endregion
