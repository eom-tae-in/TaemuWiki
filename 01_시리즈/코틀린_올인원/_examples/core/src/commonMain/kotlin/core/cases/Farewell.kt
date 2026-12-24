// 노트: 62-12_스마트_캐스트_불가_오류
package core.cases

// region rushed
class Table(val number: Int, var guest: String?)

class Counter {
    private val closed = mutableListOf<Int>()

    fun farewell(table: Table): String {
        if (table.guest != null) {
            settle(table)
            return "${table.guest!!}님, 또 오세요"   // 막길래 !!를 붙였다
        }
        return "빈 자리예요"
    }

    /** 계산을 마치면 자리를 비운다 */
    private fun settle(table: Table) {
        closed += table.number
        table.guest = null
    }
}
// endregion

// region fixed
class CarefulCounter {
    private val closed = mutableListOf<Int>()

    fun farewell(table: Table): String {
        val guest = table.guest ?: return "빈 자리예요"
        settle(table)
        return "${guest}님, 또 오세요"
    }

    private fun settle(table: Table) {
        closed += table.number
        table.guest = null
    }
}
// endregion

/** 다른 모듈에서 볼 공개 프로퍼티 */
class OrderSlip(val number: Int, val memo: String?)

// region by-type
sealed interface Seat {
    val number: Int
}
class Empty(override val number: Int) : Seat
class Taken(override val number: Int, val guest: String) : Seat

fun farewell(seat: Seat): String = when (seat) {
    is Empty -> "빈 자리예요"
    is Taken -> "${seat.guest}님, 또 오세요"
}
// endregion
