// 노트: 22-05_계약(contracts)
@file:OptIn(ExperimentalContracts::class)

package core.meta.errors

import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.ExperimentalExtendedContracts
import kotlin.contracts.contract

// region no-contract
fun String?.hasText(): Boolean = this != null && isNotBlank()

fun tag(name: String?): Int = if (name.hasText()) name.length else 0 // ❌ 컴파일 오류(UNSAFE_CALL)

fun run(block: () -> Unit) = block()

fun sum(): Int {
    val sum: Int
    run { sum = 6_000 } // ❌ 컴파일 오류(CAPTURED_VAL_INITIALIZATION)
    return sum // ❌ 컴파일 오류(UNINITIALIZED_VARIABLE)
}
// endregion

// region places
interface Checker {
    fun ok(value: Any?): Boolean {
        contract { returns(true) implies (value is String) } // ❌ 컴파일 오류(CONTRACT_NOT_ALLOWED)
        return value is String
    }
}

fun late(value: Any?): Boolean {
    println("먼저 한 줄")
    contract { returns(true) implies (value is String) } // ❌ 컴파일 오류(CONTRACT_NOT_ALLOWED)
    return value is String
}

fun big(value: Int): Boolean {
    contract { returns(true) implies (value > 3) } // ❌ 컴파일 오류(ERROR_IN_CONTRACT_DESCRIPTION)
    return value > 3
}
// endregion

// region holds-in-alone
@OptIn(ExperimentalExtendedContracts::class)
fun showIf(condition: Boolean, block: () -> Unit) {
    contract { condition holdsIn block }
    if (condition) block()
}

fun length(value: Any?) = showIf(value is String) {
    println(value.length) // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
}
// endregion
