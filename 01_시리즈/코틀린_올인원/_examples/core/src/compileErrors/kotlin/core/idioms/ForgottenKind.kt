// 노트: 56-02. 넣지 않은 값은 컴파일러가 알려 줘요.
package core.idioms

enum class Kind(val feePerDay: Int) { BOOK(100), DVD(500) }

data class Loan(val title: String, val kind: Kind, val daysLate: Int = 0)

// region forgotten
val forgotten = Loan(title = "새 책", daysLate = 1) // ❌ 컴파일 오류(NO_VALUE_FOR_PARAMETER)
// endregion
