// 노트: 52-01_IntelliJ_IDEA_활용
package core.tooling

// region names
data class Guest(val name: String)
data class Menu(val name: String, val price: Int)

fun receipt(guest: Guest, menu: Menu): String =
    "${guest.name} 님, ${menu.name} ${menu.price}원"
// endregion

@Suppress("CanBeVal")
object Draft {
    // region draft
    fun lateCount(daysLate: List<Int>): Int {
        var limit = 7
        return daysLate.filter { it > limit }.count()
    }

    fun firstGuest(names: List<String>): String {
        val first = names.firstOrNull()
        if (first == null) return "없음"
        return first
    }
    // endregion
}

object Fixed {
    // region fixed
    fun lateCount(daysLate: List<Int>): Int {
        val limit = 7
        return daysLate.count { it > limit }
    }

    fun firstGuest(names: List<String>): String {
        val first = names.firstOrNull() ?: return "없음"
        return first
    }
    // endregion
}

// region eager
fun labels(prices: List<Int>, log: (String) -> Unit): List<String> = prices
    .filter { log("거르기 $it"); it >= 4000 }
    .map { log("붙이기 $it"); "${it}원" }
// endregion

// region lazy
fun labelsBySequence(prices: List<Int>, log: (String) -> Unit): List<String> = prices
    .asSequence()
    .filter { log("거르기 $it"); it >= 4000 }
    .map { log("붙이기 $it"); "${it}원" }
    .toList()
// endregion
