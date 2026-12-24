package core.idioms

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LoansTest {
    private fun oldLoan(title: String?, kind: String?, daysLate: Int) = OldLoan().apply {
        setTitle(title)
        setKind(kind)
        setDaysLate(daysLate)
    }

    private val oldLoans = listOf(
        oldLoan("코틀린 입문", "BOOK", 3),
        null,
        oldLoan("여행 다큐", "DVD", 2),
        oldLoan("요리책", "BOOK", 0),
    )

    // region pin
    private val expected = """
        코틀린 입문 300원
        여행 다큐 1000원
        합계 1300원
    """.trimIndent()

    @Test
    fun javaStyleAnswer() = assertEquals(expected, LoanUtils.makeReport(oldLoans))

    @Test
    fun emptyAnswer() = assertEquals("합계 0원", LoanUtils.makeReport(emptyList()))
    // endregion

    private val loans = listOf(
        Loan("코틀린 입문", Kind.BOOK, 3),
        Loan("여행 다큐", Kind.DVD, 2),
        Loan("요리책", Kind.BOOK),
    )

    @Test
    fun everyStepKeepsTheAnswer() {
        assertEquals(expected, reportByLoop(loans))
        assertEquals(expected, report(loans))
        assertEquals("합계 0원", report(emptyList()))
    }

    @Test
    @Suppress("DEPRECATION")
    fun bridgeKeepsOldCallersWorking() = assertEquals(expected, reportOld(oldLoans))

    @Test
    fun forgottenSetterFailsFarAway() {
        val forgotten = OldLoan().apply { setTitle("새 책"); setDaysLate(1) }
        val failure = assertFailsWith<IllegalArgumentException> { LoanUtils.makeReport(listOf(forgotten)) }
        assertEquals("모르는 종류: null", failure.message)
    }
}
