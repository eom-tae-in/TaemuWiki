// 객체지향과 함수형 복습 (노트 20-99_객체지향과_함수형_복습)
package core.paradigms

// region quiz-copy
data class Board(val name: String, val cells: List<MutableList<Int>>)

fun quizCopy(): List<Int> {
    val first = Board("가", listOf(mutableListOf(1), mutableListOf(2)))
    val second = first.copy(name = "나")
    val third = first.copy(cells = first.cells.map { it.toMutableList() })
    first.cells[0] += 9
    return listOf(first.cells[0].size, second.cells[0].size, third.cells[0].size)
}
// endregion

// region quiz-wrap
fun quizWrap(): Pair<Int, Int> {
    val half = PercentOff(50)
    val twice = object : PricePolicy {
        override fun apply(price: Int): Int = half.apply(half.apply(price))
    }
    return Ticket(8_000, half).pay() to Ticket(8_000, twice).pay()
}
// endregion

// region parking
sealed interface ParkingEvent {
    data class Entered(val car: String, val minute: Int) : ParkingEvent

    data class Left(val car: String, val minute: Int) : ParkingEvent
}

data class Receipt(val car: String, val fee: Int)

data class ParkingLot(val inside: Map<String, Int> = emptyMap(), val receipts: List<Receipt> = emptyList())

fun interface FeeRule {
    fun feeFor(minutes: Int): Int
}

fun ParkingLot.on(event: ParkingEvent, rule: FeeRule): ParkingLot = when (event) {
    is ParkingEvent.Entered -> copy(inside = inside + (event.car to event.minute))
    is ParkingEvent.Left -> {
        val enteredAt = inside[event.car]
        if (enteredAt == null) {
            this
        } else {
            copy(
                inside = inside - event.car,
                receipts = receipts + Receipt(event.car, rule.feeFor(event.minute - enteredAt)),
            )
        }
    }
}

class ParkingDesk(private val rule: FeeRule, private val print: (Receipt) -> Unit) {
    private var lot = ParkingLot()

    fun handle(event: ParkingEvent) {
        val next = lot.on(event, rule)
        next.receipts.drop(lot.receipts.size).forEach(print)
        lot = next
    }

    fun carsInside(): Set<String> = lot.inside.keys
}

val tenMinutesFree = FeeRule { minutes -> if (minutes <= 10) 0 else (minutes - 10 + 9) / 10 * 500 }
// endregion
