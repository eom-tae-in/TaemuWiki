// 노트: 56-02_자바식_코드를_코틀린답게
package core.idioms

// region loan
class OldLoan {
    private var title: String? = null
    private var kind: String? = null
    private var daysLate: Int = 0

    fun getTitle(): String? { return title }
    fun setTitle(title: String?) { this.title = title }
    fun getKind(): String? { return kind }
    fun setKind(kind: String?) { this.kind = kind }
    fun getDaysLate(): Int { return daysLate }
    fun setDaysLate(daysLate: Int) { this.daysLate = daysLate }
}
// endregion

object LoanUtils {
    // region fee
    fun calculateFee(loan: OldLoan?): Int {
        if (loan == null) {
            return 0
        }
        if (loan.getKind() == "BOOK") {
            return loan.getDaysLate() * 100
        } else if (loan.getKind() == "DVD") {
            return loan.getDaysLate() * 500
        } else {
            throw IllegalArgumentException("모르는 종류: " + loan.getKind())
        }
    }
    // endregion

    // region report
    fun makeReport(loans: List<OldLoan?>): String {
        val builder = StringBuilder()
        var total = 0
        for (i in 0..loans.size - 1) {
            val loan = loans.get(i)
            if (loan != null && loan.getDaysLate() > 0) {
                val fee = calculateFee(loan)
                builder.append(loan.getTitle() + " " + fee + "원\n")
                total = total + fee
            }
        }
        builder.append("합계 " + total + "원")
        return builder.toString()
    }
    // endregion
}
