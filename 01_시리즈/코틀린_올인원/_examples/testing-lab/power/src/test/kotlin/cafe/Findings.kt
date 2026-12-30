package cafe

import kotlin.powerassert.ExperimentalPowerAssert
import kotlin.powerassert.PowerAssert
import kotlin.powerassert.toDefaultMessage

// region findings
class Findings {
    val messages = mutableListOf<String>()

    fun check(passed: Boolean, message: () -> String = { "" }) {
        if (!passed) messages += message()
    }
}

fun checkAll(block: Findings.() -> Unit) {
    val messages = Findings().apply(block).messages
    if (messages.isNotEmpty()) throw AssertionError(messages.joinToString("\n"))
}
// endregion

// region annotated
@OptIn(ExperimentalPowerAssert::class)
@PowerAssert
fun mustHold(passed: Boolean) {
    if (passed) return
    val picture = PowerAssert.explanation?.toDefaultMessage()
    throw AssertionError(picture ?: "약속이 깨졌어요")
}
// endregion
