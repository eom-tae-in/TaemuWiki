package loan

import java.time.LocalDate

// region port
interface LoanStore {
    fun loansOf(member: MemberId): List<Loan>
    fun add(loan: Loan)
}
// endregion

private const val LIMIT = 3
private const val LOAN_DAYS = 14L

// region borrow
class Borrow(private val store: LoanStore) {
    operator fun invoke(
        member: MemberId, book: BookId, today: LocalDate,
    ): BorrowResult {
        val result = decide(member, book, store.loansOf(member), today)
        if (result is BorrowResult.Borrowed) store.add(result.loan)
        return result
    }
}
// endregion

// region decide
internal fun decide(
    member: MemberId, book: BookId, loans: List<Loan>, today: LocalDate,
): BorrowResult {
    val late = loans.firstOrNull { it.isLateOn(today) }
    return when {
        late != null -> BorrowResult.HasLateBook(late)
        loans.size >= LIMIT -> BorrowResult.TooMany(LIMIT)
        else -> BorrowResult.Borrowed(
            Loan(member, book, due = today.plusDays(LOAN_DAYS)),
        )
    }
}
// endregion
