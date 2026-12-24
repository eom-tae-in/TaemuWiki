package app

import java.time.LocalDate
import kotlin.io.path.Path
import loan.BookId
import loan.Borrow
import loan.BorrowResult
import loan.MemberId
import loan.file.fileLoans

// region message
fun messageFor(result: BorrowResult): String = when (result) {
    is BorrowResult.Borrowed -> "${result.loan.due}까지 돌려주세요"
    is BorrowResult.HasLateBook -> "'${result.late.book.value}'부터 돌려주세요"
    is BorrowResult.TooMany -> "한 번에 ${result.limit}권까지예요"
}
// endregion

// region main
fun main(args: Array<String>) {
    val borrow = Borrow(fileLoans(Path("build/loans.csv")))
    val result = borrow(MemberId(args[0]), BookId(args[1]), LocalDate.now())
    println(messageFor(result))
}
// endregion
