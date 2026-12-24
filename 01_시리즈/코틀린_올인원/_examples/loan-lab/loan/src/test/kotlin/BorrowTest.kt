package loan

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

private val hana = MemberId("하나")
private val today = LocalDate.of(2026, 12, 24)

class BorrowTest {
    // region tests
    @Test
    fun lateBookStopsBorrowing() {
        val late = Loan(hana, BookId("자바"), due = today.minusDays(1))
        val borrow = Borrow(InMemoryLoans(late))

        val result = borrow(hana, BookId("코틀린"), today)
        assertEquals(BorrowResult.HasLateBook(late), result)
    }
    // endregion

    @Test
    fun bookDueTodayIsNotLate() {
        val dueToday = Loan(hana, BookId("자바"), due = today)
        val expected = Loan(hana, BookId("코틀린"), due = today.plusDays(14))

        assertEquals(BorrowResult.Borrowed(expected), decide(hana, expected.book, listOf(dueToday), today))
    }

    @Test
    fun fourthBookIsTooMany() {
        val three = List(3) { Loan(hana, BookId("책$it"), due = today) }

        assertEquals(BorrowResult.TooMany(3), decide(hana, BookId("코틀린"), three, today))
    }

    @Test
    fun borrowedLoanIsStored() {
        val store = InMemoryLoans()
        Borrow(store)(hana, BookId("코틀린"), today)

        assertEquals(listOf(BookId("코틀린")), store.loansOf(hana).map { it.book })
    }
}
