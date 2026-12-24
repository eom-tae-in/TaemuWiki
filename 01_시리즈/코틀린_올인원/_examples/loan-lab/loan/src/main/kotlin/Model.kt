package loan

import java.time.LocalDate

// region model
@JvmInline
value class MemberId(val value: String) {
    init { require(value.isNotBlank()) { "회원 번호가 비었어요" } }
}

@JvmInline
value class BookId(val value: String)

data class Loan(val member: MemberId, val book: BookId, val due: LocalDate) {
    fun isLateOn(day: LocalDate): Boolean = due < day
}
// endregion

// region result
sealed interface BorrowResult {
    data class Borrowed(val loan: Loan) : BorrowResult
    data class HasLateBook(val late: Loan) : BorrowResult
    data class TooMany(val limit: Int) : BorrowResult
}
// endregion
