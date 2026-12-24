package tangled.rules

import java.time.LocalDate
import kotlin.io.path.createTempFile
import kotlin.io.path.deleteExisting
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import tangled.store.LoanFile

class BorrowTest {
    @Test
    fun lateMemberCannotBorrow() {
        val path = createTempFile("loans")
        val borrow = Borrow(LoanFile(path))
        val day = LocalDate.of(2026, 12, 1)
        assertTrue(borrow.borrow("하나", "코틀린", day))
        assertFalse(borrow.borrow("하나", "자바", day.plusDays(15)))
        path.deleteExisting()
    }
}
