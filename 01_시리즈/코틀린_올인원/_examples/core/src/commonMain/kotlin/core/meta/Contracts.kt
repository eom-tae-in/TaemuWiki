// 노트: 22-05_계약(contracts)
@file:OptIn(ExperimentalContracts::class)

package core.meta

import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.ExperimentalExtendedContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

// region returns-true
fun String?.isFilled(): Boolean {
    contract { returns(true) implies (this@isFilled != null) }
    return this != null && isNotBlank()
}

fun nameTag(name: String?): String = if (name.isFilled()) "${name.length}글자 이름표" else "빈 이름표"
// endregion

// region returns
sealed interface Payment
class Paid(val amount: Int) : Payment
class Waiting(val reason: String) : Payment

fun requirePaid(payment: Payment) {
    contract { returns() implies (payment is Paid) }
    if (payment !is Paid) throw IllegalStateException("아직 결제 전이에요")
}

fun receipt(payment: Payment): String {
    requirePaid(payment)
    return "${payment.amount}원 영수증"
}
// endregion

// region calls-in-place
fun <T> logged(name: String, log: MutableList<String>, block: () -> T): T {
    contract { callsInPlace(block, InvocationKind.EXACTLY_ONCE) }
    log += "$name 시작"
    return block().also { log += "$name 끝" }
}

fun total(log: MutableList<String>): Int {
    val sum: Int
    logged("합계", log) { sum = 1_500 + 4_500 }
    return sum
}
// endregion

// region lie
fun String?.pretendFilled(): Boolean {
    contract { returns(true) implies (this@pretendFilled != null) }
    return true
}

fun broken(name: String?): Int = if (name.pretendFilled()) name.length else 0
// endregion

// region extended
@OptIn(ExperimentalExtendedContracts::class)
fun trimmed(text: String?): String? {
    contract { (text != null) implies returnsNotNull() }
    return text?.trim()
}

fun shortName(name: String): Int = trimmed(name).length
// endregion

// region holds-in
@OptIn(ExperimentalExtendedContracts::class)
fun showIf(condition: Boolean, block: () -> Unit) {
    contract {
        condition holdsIn block
        callsInPlace(block, InvocationKind.AT_MOST_ONCE)
    }
    if (condition) block()
}

fun lengthIfText(value: Any?): Int {
    var length = 0
    showIf(value is String) { length = value.length }
    return length
}
// endregion
