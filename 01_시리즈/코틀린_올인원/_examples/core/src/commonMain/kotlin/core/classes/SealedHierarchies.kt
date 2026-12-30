// 노트: 13-08_sealed_클래스와_닫힌_계층
package core.classes

// region sealed
sealed interface Payment {
    data class Card(val number: String, val months: Int) : Payment
    data class Transfer(val bank: String) : Payment
    data object Cash : Payment
}
// endregion

// region exhaustive
fun receipt(payment: Payment): String = when (payment) {
    is Payment.Card -> "카드 ${payment.number.takeLast(4)}, ${payment.months}개월"
    is Payment.Transfer -> "${payment.bank} 이체"
    Payment.Cash -> "현금"
}
// endregion

// region guard
fun fee(payment: Payment): Int = when (payment) {
    is Payment.Card if payment.months > 1 -> 500 * payment.months
    is Payment.Card -> 0
    is Payment.Transfer -> 100
    Payment.Cash -> 0
}
// endregion

// region impossible-states
class LooseScreenState(val loading: Boolean, val items: List<String>?, val error: String?)

sealed interface ScreenState {
    data object Loading : ScreenState
    data class Loaded(val items: List<String>) : ScreenState
    data class Failed(val message: String) : ScreenState
}

fun render(state: ScreenState): String = when (state) {
    ScreenState.Loading -> "불러오는 중"
    is ScreenState.Loaded -> if (state.items.isEmpty()) "비어 있어요" else state.items.joinToString()
    is ScreenState.Failed -> "실패: ${state.message}"
}
// endregion

// region two-levels
sealed interface AppError {
    sealed interface Network : AppError
    data object Timeout : Network
    data class Server(val code: Int) : Network
    data class Invalid(val field: String) : AppError
}

fun canRetry(error: AppError): Boolean = when (error) {
    is AppError.Network -> true                              // 두 종류를 한꺼번에
    is AppError.Invalid -> false
}
// endregion
