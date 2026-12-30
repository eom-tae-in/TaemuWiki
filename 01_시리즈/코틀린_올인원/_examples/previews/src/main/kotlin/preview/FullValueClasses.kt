// 노트: 23-03_다중_필드_value_class
package preview.values

// region money
value class Money(val amount: Long, val currency: String) {
    init { require(amount >= 0) { "금액은 0 이상이에요: $amount" } }

    operator fun plus(other: Money): Money {
        require(currency == other.currency) { "통화가 달라요" }
        return Money(amount + other.amount, currency)
    }
}
// endregion

// region hierarchy
sealed interface Fee

value class Paid(val money: Money) : Fee

value object Free : Fee

fun text(fee: Fee): String = when (fee) {
    is Paid -> "${fee.money.amount}${fee.money.currency}"
    Free -> "무료"
}
// endregion

// region abstract
sealed value class Period<T : Comparable<T>> protected constructor(start: T, end: T) {
    init { require(start <= end) { "시작이 끝보다 늦어요: $start > $end" } }
}

value class Hours(val start: Int, val end: Int) : Period<Int>(start, end)
// endregion

// region inline
@JvmInline
value class OrderId(val value: Int)

value class Seat(val number: Int)

fun find(id: OrderId): Int = id.value

fun sit(seat: Seat): Int = seat.number
// endregion

// region shallow
value class Playlist(val songs: MutableList<String>)
// endregion
