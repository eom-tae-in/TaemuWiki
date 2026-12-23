// 노트: 11-03_안전한_호출과_엘비스_연산자
package core.nullsafety.errors

// region safe-call-rules
class Seat(val label: String)
class Ticket(val seat: Seat)

fun safeCallRules(ticket: Ticket?): Int {
    return ticket?.seat.label.length // ❌ 컴파일 오류(UNSAFE_CALL)
}
// endregion
