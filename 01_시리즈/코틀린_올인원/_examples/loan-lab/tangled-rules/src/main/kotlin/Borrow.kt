package tangled.rules

import java.time.LocalDate
import tangled.store.LoanFile

// region borrow
class Borrow(private val file: LoanFile) {
    fun borrow(member: String, book: String, today: LocalDate): Boolean {
        val lines = file.linesOf(member)
        val late = lines.any { LocalDate.parse(it.split(",")[2]) < today }   // 파일의 모양을 안다
        if (late || lines.size >= 3) return false
        file.append(member, book, today.plusDays(14))
        return true
    }
}
// endregion
