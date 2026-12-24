// 노트: 56-02_자바식_코드를_코틀린답게
package core.idioms

// region loan
enum class Kind(val feePerDay: Int) { BOOK(100), DVD(500) }

data class Loan(val title: String, val kind: Kind, val daysLate: Int = 0)
// endregion

// region fee
val Loan.fee: Int get() = daysLate * kind.feePerDay
// endregion

// region loop
fun reportByLoop(loans: List<Loan>): String {
    val builder = StringBuilder()
    var total = 0
    for (loan in loans) {
        if (loan.daysLate > 0) {
            builder.append("${loan.title} ${loan.fee}원\n")
            total += loan.fee
        }
    }
    builder.append("합계 ${total}원")
    return builder.toString()
}
// endregion

// region report
fun report(loans: List<Loan>): String {
    val late = loans.filter { it.daysLate > 0 }
    val lines = late.map { "${it.title} ${it.fee}원" } + "합계 ${late.sumOf { it.fee }}원"
    return lines.joinToString("\n")
}
// endregion

// region bridge
@Deprecated("Loan을 바로 만들어 쓰세요.", ReplaceWith("report(loans)"))
fun reportOld(loans: List<OldLoan?>): String = report(loans.filterNotNull().map { it.toLoan() })

fun OldLoan.toLoan(): Loan = Loan(
    title = requireNotNull(getTitle()) { "제목이 없어요" },
    kind = Kind.valueOf(requireNotNull(getKind()) { "종류가 없어요" }),
    daysLate = getDaysLate(),
)
// endregion
