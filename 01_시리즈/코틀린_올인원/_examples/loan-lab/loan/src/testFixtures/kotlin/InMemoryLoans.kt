package loan

// region fake
class InMemoryLoans(vararg loans: Loan) : LoanStore {
    private val loans = loans.toMutableList()

    override fun loansOf(member: MemberId): List<Loan> =
        loans.filter { it.member == member }

    override fun add(loan: Loan) { loans += loan }
}
// endregion
