// 안쪽 함수를 하나씩 확인하는 단위 테스트의 본보기 (해설 해설_00_콘솔_가계부)
package exercise.ledger

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LedgerPartsTest {
    @Test
    fun amountsMayHaveCommas() {
        assertEquals(8_500, parseAmount("8,500"))
        assertNull(parseAmount(""))
        assertNull(parseAmount("3000000000"))
    }

    @Test
    fun dateBoundaries() {
        for (good in listOf("2026-01-01", "2026-12-31")) assertTrue(isDate(good), good)
        for (bad in listOf("2026-00-10", "2026-12-00", "26-12-03", "2026-12", "2026-1a-03")) assertFalse(isDate(bad), bad)
    }

    @Test
    fun transferKeepsBothAccounts() {
        val parsed = parseLine("2026-12-26 | 이체 | 100,000 | 통장 > 저축")
        assertIs<ParsedLine.Valid>(parsed)
        assertEquals(Transaction.Transfer("2026-12-26", 100_000, "통장", "저축"), parsed.transaction)
    }

    @Test
    fun wonFormatting() {
        val cases = mapOf(0L to "0원", 999L to "999원", 1_000L to "1,000원", -50_000L to "-50,000원", 4_000_000_000L to "4,000,000,000원")
        for ((amount, text) in cases) assertEquals(text, formatWon(amount), "입력: $amount")
    }

    @Test
    fun sameTotalsFallBackToName() {
        val expenses = listOf(
            Transaction.Expense("2026-12-01", 100, "나"),
            Transaction.Expense("2026-12-02", 100, "가"),
        )
        assertEquals(listOf("가" to 100L, "나" to 100L), categoriesOf(expenses))
    }
}
