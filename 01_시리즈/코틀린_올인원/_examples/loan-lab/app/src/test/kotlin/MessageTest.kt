package app

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import loan.BookId
import loan.Borrow
import loan.InMemoryLoans
import loan.Loan
import loan.MemberId

class MessageTest {
    private val hana = MemberId("하나")
    private val today = LocalDate.of(2026, 12, 24)

    @Test
    fun tellsTheDueDate() {
        val result = Borrow(InMemoryLoans())(hana, BookId("코틀린"), today)
        assertEquals("2027-01-07까지 돌려주세요", messageFor(result))
    }

    @Test
    fun tellsWhichBookIsLate() {
        val late = Loan(hana, BookId("자바"), today.minusDays(1))
        assertEquals("'자바'부터 돌려주세요", messageFor(Borrow(InMemoryLoans(late))(hana, BookId("코틀린"), today)))
    }
}
