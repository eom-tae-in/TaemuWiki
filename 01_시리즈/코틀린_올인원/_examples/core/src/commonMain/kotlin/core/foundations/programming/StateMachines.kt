// 03-06 상태 머신 기초 — 상태, 사건, 전이를 코드로 적기
package core.foundations.programming

// region states
enum class OrderState { PLACED, PAID, SHIPPED, DELIVERED, CANCELLED }   // 주문됨·결제됨·배송 중·배송 완료·취소됨
enum class OrderEvent { PAY, SHIP, DELIVER, CANCEL }                    // 결제·발송·도착·취소
// endregion

// region transition
/** 전이 함수: (지금 상태, 일어난 사건) → 다음 상태. 허용하지 않는 조합이면 null */
fun next(state: OrderState, event: OrderEvent): OrderState? = when (state) {
    OrderState.PLACED -> when (event) {
        OrderEvent.PAY -> OrderState.PAID
        OrderEvent.CANCEL -> OrderState.CANCELLED
        else -> null
    }
    OrderState.PAID -> when (event) {
        OrderEvent.SHIP -> OrderState.SHIPPED
        OrderEvent.CANCEL -> OrderState.CANCELLED   // 결제 뒤에도 발송 전이면 취소할 수 있다
        else -> null
    }
    OrderState.SHIPPED -> when (event) {
        OrderEvent.DELIVER -> OrderState.DELIVERED
        else -> null                                 // 발송된 뒤에는 취소할 수 없다
    }
    OrderState.DELIVERED, OrderState.CANCELLED -> null   // 끝 상태: 더 이상 바뀌지 않는다
}
// endregion

// region run
/** 시작 상태에서 사건을 차례로 적용하며, 전이와 거부를 기록한다. */
fun runOrder(events: List<OrderEvent>): List<String> {
    val log = mutableListOf<String>()
    var state = OrderState.PLACED
    for (event in events) {
        val target = next(state, event)
        if (target == null) {
            log += "$state: $event 거부"
        } else {
            log += "$state --$event--> $target"
            state = target
        }
    }
    return log
}
// endregion

// region table
/** 같은 규칙을 표로: (상태, 사건) → 다음 상태. 표에 없는 조합은 허용하지 않는다. */
val orderTransitions: Map<Pair<OrderState, OrderEvent>, OrderState> = mapOf(
    (OrderState.PLACED to OrderEvent.PAY) to OrderState.PAID,
    (OrderState.PLACED to OrderEvent.CANCEL) to OrderState.CANCELLED,
    (OrderState.PAID to OrderEvent.SHIP) to OrderState.SHIPPED,
    (OrderState.PAID to OrderEvent.CANCEL) to OrderState.CANCELLED,
    (OrderState.SHIPPED to OrderEvent.DELIVER) to OrderState.DELIVERED,
)

fun nextByTable(state: OrderState, event: OrderEvent): OrderState? = orderTransitions[state to event]
// endregion

// region flags
/** 상태를 Boolean 여러 개로 흩어 두면, 말이 안 되는 조합도 만들 수 있다. */
class OrderFlags {
    var paid = false
    var shipped = false
    var cancelled = false
}

fun impossibleCombination(): Boolean {
    val order = OrderFlags()
    order.shipped = true
    order.cancelled = true             // 막는 규칙이 어디에도 없다
    return order.shipped && order.cancelled   // true: "배송 중인데 취소됨"
}
// endregion
