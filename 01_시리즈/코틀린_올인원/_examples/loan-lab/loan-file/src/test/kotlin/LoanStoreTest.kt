package loan.file

import java.time.LocalDate
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import loan.BookId
import loan.InMemoryLoans
import loan.Loan
import loan.LoanStore
import loan.MemberId

// region contract
abstract class LoanStoreContract {
    abstract fun newStore(): LoanStore

    @Test
    fun returnsOnlyThatMembersLoans() {
        val store = newStore()
        val due = LocalDate.of(2027, 1, 7)
        val hana = Loan(MemberId("하나"), BookId("코틀린"), due)
        store.add(hana)
        store.add(hana.copy(member = MemberId("두리")))

        assertEquals(listOf(hana), store.loansOf(MemberId("하나")))
    }
}
// endregion

// region stores
class FileLoansTest : LoanStoreContract() {
    override fun newStore() =
        fileLoans(createTempDirectory("loans").resolve("loans.csv"))
}

class InMemoryLoansTest : LoanStoreContract() {
    override fun newStore() = InMemoryLoans()
}
// endregion
