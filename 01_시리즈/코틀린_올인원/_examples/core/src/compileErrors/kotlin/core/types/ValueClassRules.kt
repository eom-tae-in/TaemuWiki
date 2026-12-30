// 노트: 10-07_타입_별칭(typealias)
package core.types.errors

// region value-class-rules
@JvmInline
value class BuyerId(val value: Long)

@JvmInline
value class TicketId(val value: Long)

fun refund(buyer: BuyerId, ticket: TicketId) {}

fun swapped(buyer: BuyerId, ticket: TicketId) {
    refund(
        ticket, // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
        buyer, // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
    )
}
// endregion
