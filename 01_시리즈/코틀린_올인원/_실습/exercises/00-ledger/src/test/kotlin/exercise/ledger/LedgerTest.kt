package exercise.ledger

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LedgerTest {
    private val ledger = Ledger()

    private fun record(vararg lines: String) {
        for (line in lines) assertEquals(AddResult.Added, ledger.add(line), "입력: $line")
    }

    private fun recordDecember() = record(
        "2026-12-25 | 수입 | 3,000,000 | 월급",
        "2026-12-03 | 지출 | 8,500 | 식비",
        "2026-12-26 | 이체 | 100,000 | 통장 > 저축",
        "2026-12-03 | 지출 | 3500 | 교통",
        "2026-12-10 | 지출 | 8,500 | 식비",
        "2026-11-30 | 지출 | 50,000 | 선물",
    )

    @Test
    fun brokenLinesAreRejectedWithReasons() {
        val cases = mapOf(
            "" to "빈 줄이에요",
            "   " to "빈 줄이에요",
            "2026-12-03 | 지출" to "칸이 4개여야 해요: 2개",
            "2026-13-01 | 지출 | 100 | 식비" to "날짜가 이상해요: 2026-13-01",
            "2026-12-32 | 지출 | 100 | 식비" to "날짜가 이상해요: 2026-12-32",
            "12월 3일 | 지출 | 100 | 식비" to "날짜가 이상해요: 12월 3일",
            "2026-12-03 | 저축 | 100 | 식비" to "모르는 종류예요: 저축",
            "2026-12-03 | 지출 | 공짜 | 식비" to "금액이 이상해요: 공짜",
            "2026-12-03 | 지출 | 0 | 식비" to "금액이 이상해요: 0",
            "2026-12-03 | 지출 | -100 | 식비" to "금액이 이상해요: -100",
            "2026-12-03 | 지출 | 100 | " to "내용이 비었어요",
            "2026-12-03 | 이체 | 100 | 통장" to "이체는 '어디 > 어디'로 적어요: 통장",
            "2026-12-03 | 이체 | 100 | 통장 >" to "이체는 '어디 > 어디'로 적어요: 통장 >",
        )
        for ((line, reason) in cases) {
            assertEquals(AddResult.Rejected(reason), ledger.add(line), "입력: '$line'")
        }
    }

    @Test
    fun firstProblemWins() {
        assertEquals(AddResult.Rejected("날짜가 이상해요: 어제"), ledger.add("어제 | 저축 | 공짜 | "))
        assertEquals(AddResult.Rejected("모르는 종류예요: 저축"), ledger.add("2026-12-03 | 저축 | 공짜 | "))
    }

    @Test
    fun rejectedLinesAreNotRecorded() {
        ledger.add("2026-12-03 | 지출 | 공짜 | 식비")
        assertEquals(emptyList(), ledger.lines("2026-12"))
        assertEquals(0L, ledger.expense("2026-12"))
    }

    @Test
    fun linesAreSortedByDate() {
        recordDecember()
        val expected = listOf(
            "12-03 지출 식비 8,500원",
            "12-03 지출 교통 3,500원",
            "12-10 지출 식비 8,500원",
            "12-25 수입 월급 3,000,000원",
            "12-26 이체 통장 > 저축 100,000원",
        )
        assertEquals(expected, ledger.lines("2026-12"))
    }

    @Test
    fun totalsIgnoreTransfersAndOtherMonths() {
        recordDecember()
        assertEquals(3_000_000L, ledger.income("2026-12"))
        assertEquals(20_500L, ledger.expense("2026-12"))
        assertEquals(50_000L, ledger.expense("2026-11"))
        assertEquals(0L, ledger.income("2026-11"))
    }

    @Test
    fun hugeTotalsDoNotOverflow() {
        record("2026-12-01 | 수입 | 2,000,000,000 | 복권", "2026-12-02 | 수입 | 2,000,000,000 | 복권")
        assertEquals(4_000_000_000L, ledger.income("2026-12"))
    }

    @Test
    fun categoriesComeInOrder() {
        recordDecember()
        record("2026-12-11 | 지출 | 3,500 | 간식")
        assertEquals(listOf("식비" to 17_000L, "간식" to 3_500L, "교통" to 3_500L), ledger.expenseByCategory("2026-12"))
        assertEquals("식비", ledger.topCategory("2026-12"))
        assertNull(ledger.topCategory("2027-01"))
    }

    @Test
    fun decemberReport() {
        recordDecember()
        val expected = """
            2026-12 가계부
            수입 3,000,000원
            지출 20,500원
            남은 돈 2,979,500원
            많이 쓴 곳
            - 식비 17,000원
            - 교통 3,500원
        """.trimIndent()
        assertEquals(expected, ledger.report("2026-12"))
    }

    @Test
    fun reportsForUnusualMonths() {
        assertEquals("2026-12에는 적은 것이 없어요", ledger.report("2026-12"))
        record("2026-12-26 | 이체 | 100 | 통장 > 저축")
        assertEquals("2026-12 가계부\n수입 0원\n지출 0원\n남은 돈 0원", ledger.report("2026-12"))
        record("2026-11-30 | 지출 | 50,000 | 선물")
        assertEquals("2026-11 가계부\n수입 0원\n지출 50,000원\n남은 돈 -50,000원\n많이 쓴 곳\n- 선물 50,000원", ledger.report("2026-11"))
    }
}
