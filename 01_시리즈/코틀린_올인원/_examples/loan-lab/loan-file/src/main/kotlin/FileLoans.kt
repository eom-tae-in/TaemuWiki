package loan.file

import java.nio.file.Path
import java.nio.file.StandardOpenOption.APPEND
import java.nio.file.StandardOpenOption.CREATE
import java.time.LocalDate
import kotlin.io.path.exists
import kotlin.io.path.readLines
import kotlin.io.path.writeText
import loan.BookId
import loan.Loan
import loan.LoanStore
import loan.MemberId

// region adapter
fun fileLoans(path: Path): LoanStore = FileLoans(path)

internal class FileLoans(private val path: Path) : LoanStore {
    override fun loansOf(member: MemberId): List<Loan> =
        if (path.exists()) {
            path.readLines().map(::parseLoan).filter { it.member == member }
        } else {
            emptyList()
        }

    override fun add(loan: Loan) {
        val line = loan.toLine() + "\n"
        path.writeText(line, options = arrayOf(CREATE, APPEND))
    }
}
// endregion

// region mapping
internal fun Loan.toLine(): String = "${member.value},${book.value},$due"

internal fun parseLoan(line: String): Loan {
    val (member, book, due) = line.split(",")
    return Loan(MemberId(member), BookId(book), LocalDate.parse(due))
}
// endregion
