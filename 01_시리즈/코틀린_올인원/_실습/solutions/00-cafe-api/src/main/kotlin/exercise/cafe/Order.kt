package exercise.cafe

import exercise.cafe.Status.CANCELLED
import exercise.cafe.Status.MAKING
import exercise.cafe.Status.PICKED_UP
import exercise.cafe.Status.READY
import exercise.cafe.Status.WAITING
import kotlinx.serialization.Serializable

@Serializable
enum class Status { WAITING, MAKING, READY, PICKED_UP, CANCELLED }

@Serializable
data class NewOrder(val menu: String, val cups: Int = 1)

@Serializable
data class Order(val id: Int, val menu: String, val cups: Int, val status: Status)

fun Status.canMoveTo(next: Status): Boolean = when (this) {
    WAITING -> next == MAKING || next == CANCELLED
    MAKING -> next == READY
    READY -> next == PICKED_UP
    PICKED_UP, CANCELLED -> false
}

fun NewOrder.problems(): List<String> = buildList {
    if (menu.isBlank()) add("메뉴를 적어 주세요")
    if (menu.length > 50) add("메뉴 이름은 50자까지예요")
    if (cups !in 1..10) add("1잔에서 10잔까지 주문할 수 있어요")
}
